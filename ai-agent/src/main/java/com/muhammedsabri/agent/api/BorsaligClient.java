// P-13.1 – BorsaLig API istemcisi, P-13.2 – hakemin gözlemcisi, P-13.3 – aynı anda istek, P-13.5 – aynı anda atılanların grubu
package com.muhammedsabri.agent.api;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpClient.Version;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;

// Kullanıcı adıyla seçilir ("yatirimci1"), şifre ve token bu sınıftan dışarı çıkmaz (NFR-SEC-02).
public class BorsaligClient {

	// Tokensız istek atan kullanıcı.
	public static final String ANONYMOUS = "misafir";

	private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");
	private static final String UNAUTHORIZED_CODE = "1005";
	private static final int RESPONSE_LIMIT = 500;

	// "password", "oldPassword", "token" … alanlarının değeri. JSON'ı ayrıştırmadan arar, bozuk gövdede de çalışır.
	// "++" ve "*+" geri dönmeden ilerler: onlarsız binlerce karakterlik bir değerde yığın taşıyor ve ajan çöküyordu.
	private static final Pattern SECRET_FIELD = Pattern
			.compile("(\"[^\"]*(?:password|token)\"\\s*:\\s*)\"(?:[^\"\\\\]++|\\\\.)*+\"", Pattern.CASE_INSENSITIVE);

	// Yönlendirme izlenmez: uygulama başka bir adrese yönlendirse bile istek localhost'tan çıkmaz.
	private static final HttpClient HTTP = HttpClient.newBuilder()
			.version(Version.HTTP_1_1)
			.followRedirects(Redirect.NEVER)
			.connectTimeout(Duration.ofSeconds(5))
			.build();

	private final String target;
	private final Map<String, Account> accounts;
	private final Map<String, String> tokens;
	private final Set<String> secrets;
	private final List<Step> steps = new ArrayList<>();
	private int groups;

	public BorsaligClient(String target) {
		this.target = requireLocal(target);
		this.accounts = new ConcurrentHashMap<>();
		this.tokens = new ConcurrentHashMap<>();
		this.secrets = ConcurrentHashMap.newKeySet();
	}

	private BorsaligClient(BorsaligClient other) {
		this.target = other.target;
		this.accounts = other.accounts;
		this.tokens = other.tokens;
		this.secrets = other.secrets;
	}

	// Aynı kullanıcılar ve oturumlar, ayrı adım listesi: hakemin okumaları denemenin adımlarına karışmaz.
	public BorsaligClient observer() {
		return new BorsaligClient(this);
	}

	// Ajan emir verir, saati ve fiyatları değiştirir. Yanlış yazılan bir adres canlıya gitmesin (NFR-TST-04).
	private static String requireLocal(String target) {
		try {
			URI uri = URI.create(target);
			boolean onlyHost = uri.getPath() == null || uri.getPath().isEmpty() || uri.getPath().equals("/");
			if ("http".equals(uri.getScheme()) && uri.getHost() != null && onlyHost
					&& LOCAL_HOSTS.contains(uri.getHost().toLowerCase())) {
				return "http://" + uri.getHost() + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
			}
		} catch (IllegalArgumentException e) {
			// Aşağıdaki açıklayıcı hata verilir.
		}
		throw new AgentException("Ajan sadece http://localhost adresini test eder: " + target);
	}

	public void addUser(String name, String email, String password) {
		accounts.put(name, new Account(email, password));
		secrets.add(password);
	}

	// body: null → gövde yok, String → olduğu gibi gönderilir, başka nesne → JSON'a çevrilir.
	public Step send(String user, String method, String path, Object body) {
		return send(new Request(user, method, path, body == null || body instanceof String ? (String) body : Json.write(body)));
	}

	public Step send(Request request) {
		return send(request, null);
	}

	private Step send(Request request, Integer together) {
		Instant at = Instant.now();
		long start = System.nanoTime();
		HttpResponse<String> response = exchange(request, tokenOf(request.user()));
		if (tokenRejected(request, response)) {
			// Saat ileri alınınca 24 saatlik token dolar: bir kez yeniden giriş yapılır.
			tokens.remove(request.user());
			response = exchange(request, tokenOf(request.user()));
			if (tokenRejected(request, response)) {
				throw new AgentException("Yeni alınan token da 401 aldı: " + request);
			}
		}
		return record(request, response, at, (System.nanoTime() - start) / 1_000_000, together);
	}

	// İstekleri aynı anda gönderir (INV-02: aynı hisse iki kez satılmasın). Sonuçlar verilen sıradadır.
	public List<Step> sendTogether(List<Request> requests) {
		// Girişler önceden yapılır, yoksa istekler girişi bekler ve sırayla giderdi.
		requests.forEach(request -> tokenOf(request.user()));
		CyclicBarrier start = new CyclicBarrier(requests.size());
		int group = ++groups;
		try (ExecutorService threads = Executors.newFixedThreadPool(requests.size())) {
			List<Future<Step>> results = requests.stream().map(request -> threads.submit(() -> {
				start.await();
				return send(request, group);
			})).toList();
			List<Step> sent = new ArrayList<>();
			for (Future<Step> result : results) {
				sent.add(result.get());
			}
			return sent;
		} catch (ExecutionException e) {
			throw e.getCause() instanceof AgentException cause ? cause
					: new AgentException("Aynı anda istek atılamadı", e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AgentException("Ajan durduruldu", e);
		}
	}

	// Bu istemciyle atılan istekler, sırayla. Giriş istekleri yazılmaz: istemci gerektikçe kendisi giriş yapar.
	public synchronized List<Step> steps() {
		return List.copyOf(steps);
	}

	public void requireUp() {
		HttpResponse<String> response = exchange(new Request(ANONYMOUS, "GET", "/actuator/health", null), null);
		if (response.statusCode() != 200) {
			throw new AgentException("Uygulama hazır değil, /actuator/health " + response.statusCode() + " döndü");
		}
	}

	private String tokenOf(String user) {
		return ANONYMOUS.equals(user) ? null : tokens.computeIfAbsent(user, this::login);
	}

	private String login(String user) {
		Account account = accounts.get(user);
		if (account == null) {
			throw new IllegalArgumentException("Bilinmeyen kullanıcı: " + user);
		}
		String body = Json.write(Map.of("email", account.email(), "password", account.password()));
		HttpResponse<String> response = exchange(new Request(ANONYMOUS, "POST", "/api/v1/auth/login", body), null);
		String token = Json.parse(response.body()).path("data").path("token").asText("");
		if (response.statusCode() != 200 || token.isEmpty()) {
			throw new AgentException(user + " giriş yapamadı, cevap kodu " + response.statusCode());
		}
		secrets.add(token);
		return token;
	}

	// Sadece "token geçersiz" (1005) sayılır. Pasif hesap (1007) ve yanlış şifre (1008) de 401'dir, ama bunlar
	// denenen davranışın kendisi olabilir: yeniden giriş yapılmaz, cevap olduğu gibi döner.
	private boolean tokenRejected(Request request, HttpResponse<String> response) {
		return response.statusCode() == 401 && !ANONYMOUS.equals(request.user()) && UNAUTHORIZED_CODE
				.equals(Json.parse(response.body()).path("exception").path("code").asText());
	}

	private HttpResponse<String> exchange(Request request, String token) {
		// "@baska-site.com" gibi bir yol adresin sunucu kısmını değiştirirdi.
		if (!request.path().startsWith("/")) {
			throw new IllegalArgumentException("Adres / ile başlamalı: " + request.path());
		}
		BodyPublisher body = request.body() == null ? BodyPublishers.noBody() : BodyPublishers.ofString(request.body());
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(target + request.path()))
				.timeout(Duration.ofSeconds(30))
				.method(request.method(), body);
		if (request.body() != null) {
			builder.header("Content-Type", "application/json");
		}
		if (token != null) {
			builder.header("Authorization", "Bearer " + token);
		}
		try {
			return HTTP.send(builder.build(), BodyHandlers.ofString());
		} catch (IOException e) {
			throw new AgentException("Uygulamadan cevap alınamadı: " + request, e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AgentException("Ajan durduruldu: " + request, e);
		}
	}

	private synchronized Step record(Request request, HttpResponse<String> response, Instant at, long millis,
			Integer together) {
		String text = mask(response.body());
		JsonNode json = Json.parse(text);
		String shortText = text.length() <= RESPONSE_LIMIT ? text : text.substring(0, RESPONSE_LIMIT) + "…";
		Step step = new Step(steps.size() + 1, request.user(), request.method(), request.path(), mask(request.body()),
				response.statusCode(), shortText, at.toString(), millis, together, json, request);
		steps.add(step);
		return step;
	}

	// Önce alan adına, sonra bilinen değerlere bakar: uygulama şifreyi bir hata mesajında geri yazsa da görünmez.
	private String mask(String text) {
		if (text == null) {
			return null;
		}
		String masked = SECRET_FIELD.matcher(text).replaceAll("$1\"***\"");
		for (String secret : secrets) {
			masked = masked.replace(secret, "***");
		}
		return masked;
	}

	private record Account(String email, String password) {

		@Override
		public String toString() {
			return email;
		}
	}
}
