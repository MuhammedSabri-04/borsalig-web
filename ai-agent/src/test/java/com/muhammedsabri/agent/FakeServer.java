// P-13.1, P-13.7 – Testlerin sahte BorsaLig sunucusu
package com.muhammedsabri.agent;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

// Gelen istekleri kaydeder, cevabı test belirler. Giriş isteğine kendisi cevap verir: token-1, token-2 …
public class FakeServer implements AutoCloseable {

	// Bu ayar olmadan Java'nın test sunucusu Linux'ta her cevabı yaklaşık 40 ms bekletir ve pipeline'daki testler
	// dakikalarca sürer. Sunucu sınıfı ayarı ilk kullanımda okur, bu yüzden en başta verilir.
	static {
		System.setProperty("sun.net.httpserver.nodelay", "true");
	}

	public record Call(String method, String path, String token, String body) {
	}

	public record Reply(int status, String body) {
	}

	private final HttpServer server;
	private final List<Call> calls = new CopyOnWriteArrayList<>();
	private final AtomicInteger logins = new AtomicInteger();

	public FakeServer(Function<Call, Reply> handler) throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			Call call = read(exchange);
			calls.add(call);
			Reply reply = call.path().equals("/api/v1/auth/login")
					? ok("{\"token\":\"token-" + logins.incrementAndGet() + "\"}")
					: handler.apply(call);
			if (reply.status() == 302) {
				exchange.getResponseHeaders().add("Location", reply.body());
			}
			byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(reply.status(), bytes.length == 0 ? -1 : bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		// Her istek ayrı iş parçacığında: aynı anda gelen iki istek gerçekten birlikte işlensin.
		server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		server.start();
	}

	public static Reply ok(String data) {
		return new Reply(200, "{\"result\":true,\"data\":" + data + "}");
	}

	public static Reply error(int status, String code) {
		return new Reply(status, "{\"status\":" + status + ",\"exception\":{\"code\":\"" + code + "\",\"message\":\"hata\"}}");
	}

	public String url() {
		return "http://localhost:" + server.getAddress().getPort();
	}

	public List<Call> calls() {
		return calls;
	}

	@Override
	public void close() {
		server.stop(0);
	}

	private static Call read(HttpExchange exchange) throws IOException {
		String authorization = exchange.getRequestHeaders().getFirst("Authorization");
		return new Call(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
				authorization == null ? null : authorization.replace("Bearer ", ""),
				new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
	}
}
