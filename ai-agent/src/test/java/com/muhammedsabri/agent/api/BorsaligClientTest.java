// P-13.1 – API istemcisinin testleri
package com.muhammedsabri.agent.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CyclicBarrier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Call;

class BorsaligClientTest {

	private static final String PASSWORD = "cok-gizli-sifre";

	@ParameterizedTest
	@ValueSource(strings = { "https://borsalig.onrender.com", "http://borsalig.onrender.com", "http://192.168.1.5:8080",
			"http://localhost.kotu.com", "http://localhost@kotu.com", "https://localhost:8443", "localhost:8080",
			"http://localhost:8080/baska", "", "http://bozuk adres" })
	@DisplayName("NFR-TST-04 localhost dışındaki adres reddedilir")
	void rejectsRemoteTarget(String target) {
		AgentException e = assertThrows(AgentException.class, () -> new BorsaligClient(target));
		assertTrue(e.getMessage().contains("sadece http://localhost"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://localhost:8080", "http://localhost:8080/", "http://127.0.0.1:8080", "http://[::1]:8080" })
	@DisplayName("NFR-TST-04 localhost'un üç yazılışı da kabul edilir")
	void acceptsLocalTarget(String target) {
		new BorsaligClient(target);
	}

	@Test
	@DisplayName("NFR-TST-04 yönlendirme izlenmez, / ile başlamayan yol reddedilir")
	void staysOnTarget() throws Exception {
		try (FakeServer other = new FakeServer(call -> FakeServer.ok("null"));
				FakeServer server = new FakeServer(call -> new FakeServer.Reply(302, other.url() + "/api/v1/orders"))) {
			BorsaligClient client = clientOf(server);

			assertEquals(302, client.send("ali", "GET", "/api/v1/orders", null).status());
			assertThrows(IllegalArgumentException.class, () -> client.send("ali", "GET", "@kotu.com/", null));
			assertEquals(List.of(), other.calls());
		}
	}

	@Test
	@DisplayName("INV-02 / FR-TRD-19 aynı anda gönderilen iki istek sunucuda birlikte işlenir, cevaplar verilen sıradadır")
	void sendsTogether() throws Exception {
		// Biri gelmeden diğeri cevap alamaz: istekler sırayla gitseydi ikisi de 500 alırdı.
		CyclicBarrier both = new CyclicBarrier(2);
		try (FakeServer server = new FakeServer(call -> {
			try {
				both.await(3, TimeUnit.SECONDS);
				return FakeServer.ok("\"" + call.path() + "\"");
			} catch (Exception e) {
				return FakeServer.error(500, "9999");
			}
		})) {
			List<Step> steps = clientOf(server).sendTogether(
					List.of(new Request("ali", "GET", "/bir", null), new Request("ali", "GET", "/iki", null)));
			assertEquals(List.of("/bir", "/iki"), steps.stream().map(step -> step.data().asText()).toList());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 aynı anda giden isteklerde uygulama cevap vermezse ajan açık bir hatayla durur")
	void reportsLostApplicationWhenTogether() throws Exception {
		BorsaligClient client;
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("null"))) {
			client = new BorsaligClient(server.url());
		}
		Request request = new Request(BorsaligClient.ANONYMOUS, "GET", "/bir", null);
		AgentException e = assertThrows(AgentException.class, () -> client.sendTogether(List.of(request, request)));
		assertTrue(e.getMessage().startsWith("Uygulamadan cevap alınamadı"), e.getMessage());
	}

	@Test
	@DisplayName("NFR-SEC-02 çok uzun ve kaçış karakterli şifre de maskelenir, ajan çökmez")
	void masksVeryLongPassword() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("null"))) {
			String password = "a\\\"".repeat(20_000);
			Step step = new BorsaligClient(server.url()).send(BorsaligClient.ANONYMOUS, "POST", "/api/v1/auth/login",
					"{\"password\":\"" + password + "\",\"email\":\"x@y.test\"}");
			assertEquals("{\"password\":\"***\",\"email\":\"x@y.test\"}", step.body());
		}
	}

	@Test
	@DisplayName("NFR-SEC-02 şifre ve token, uygulama geri yazsa bile adım kaydında görünmez")
	void hidesSecrets() throws Exception {
		// Kötü durum: uygulama gelen şifreyi ve token'ı cevaba koyuyor, alan adlarından da anlaşılmıyor.
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("{\"token\":\"baska-token\",\"echo\":\"" + PASSWORD
				+ " " + call.token() + "\"}"))) {
			BorsaligClient client = clientOf(server);

			Step step = client.send("ali", "PUT", "/api/v1/users/me/password",
					Map.of("oldPassword", PASSWORD, "newPassword", "yepyeni-sifre"));

			assertTrue(server.calls().getLast().body().contains("yepyeni-sifre"), "Sunucuya şifrenin aslı gider");
			assertEquals("token-1", server.calls().getLast().token());
			String written = Json.write(step) + step + step.json() + step.request();
			for (String secret : List.of(PASSWORD, "yepyeni-sifre", "token-1", "baska-token")) {
				assertFalse(written.contains(secret), secret + " kayıtta göründü: " + written);
			}
			assertEquals("*** ***", step.data().path("echo").asText());
		}
	}

	@Test
	@DisplayName("NFR-TST-02 saat ileri alınınca dolan token için bir kez yeniden giriş yapılır, istek tek adım yazılır")
	void logsInAgain() throws Exception {
		try (FakeServer server = new FakeServer(
				call -> "token-1".equals(call.token()) ? FakeServer.error(401, "1005") : FakeServer.ok("7"))) {
			BorsaligClient client = clientOf(server);

			Step step = client.send("ali", "GET", "/api/v1/orders", null);

			assertEquals(200, step.status());
			assertEquals(List.of("/api/v1/auth/login", "/api/v1/orders", "/api/v1/auth/login", "/api/v1/orders"),
					server.calls().stream().map(Call::path).toList());
			assertEquals(List.of(step), client.steps());
			// Yeni token saklanır, sonraki istek yeniden giriş yapmaz.
			client.send("ali", "GET", "/api/v1/orders", null);
			assertEquals(5, server.calls().size());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 yeni token da 401 alırsa ajan hatayla durur, sonsuza kadar denemez")
	void failsOnSecondUnauthorized() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.error(401, "1005"))) {
			BorsaligClient client = clientOf(server);

			AgentException e = assertThrows(AgentException.class, () -> client.send("ali", "GET", "/api/v1/orders", null));

			assertTrue(e.getMessage().contains("ali GET /api/v1/orders"));
			assertEquals(4, server.calls().size());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "1007", "1008" })
	@DisplayName("NFR-API-02 pasif hesap (1007) ve yanlış şifre (1008) token hatası sayılmaz, cevap olduğu gibi döner")
	void returnsOtherUnauthorized(String code) throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.error(401, code))) {
			Step step = clientOf(server).send("ali", "GET", "/api/v1/orders", null);

			assertEquals(401, step.status());
			assertEquals(code, step.errorCode());
			assertEquals(2, server.calls().size());
		}
	}

	@Test
	@DisplayName("NFR-SEC-03 misafir tokensız istek atar, 401 alınca giriş denemez")
	void sendsAnonymousRequest() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.error(401, "1005"))) {
			assertEquals(401, clientOf(server).send(BorsaligClient.ANONYMOUS, "GET", "/api/v1/orders", null).status());
			assertEquals(1, server.calls().size());
			assertNull(server.calls().getFirst().token());
		}
	}

	@Test
	@DisplayName("NFR-API-09 bozuk gövde değiştirilmeden gönderilir, JSON olmayan cevap ajanı düşürmez")
	void sendsBrokenBody() throws Exception {
		try (FakeServer server = new FakeServer(call -> new FakeServer.Reply(500, "<html>hata</html>"))) {
			Step step = clientOf(server).send("ali", "POST", "/api/v1/orders", "{\"quantity\": ");

			assertEquals("{\"quantity\": ", server.calls().getLast().body());
			assertEquals(500, step.status());
			assertEquals("<html>hata</html>", step.response());
			assertTrue(step.data().isMissingNode());
		}
	}

	@Test
	@DisplayName("NFR-API-07 para ondalık sayı olarak, hanesi kaybolmadan okunur")
	void readsMoneyExactly() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("{\"cashBalance\":98998.00}"))) {
			Step step = clientOf(server).send("ali", "GET", "/api/v1/portfolios/1", null);

			assertEquals(new BigDecimal("98998.00"), step.data().path("cashBalance").decimalValue());
		}
	}

	@Test
	@DisplayName("NFR-CI-08 uzun cevap raporda kısaltılır, denetim için tamamı durur")
	void shortensResponse() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("\"" + "a".repeat(2000) + "\""))) {
			Step step = clientOf(server).send("ali", "GET", "/api/v1/orders", null);

			assertEquals(501, step.response().length());
			assertEquals(2000, step.data().asText().length());
			assertFalse(Json.write(step).contains("a".repeat(600)));
		}
	}

	private static BorsaligClient clientOf(FakeServer server) {
		BorsaligClient client = new BorsaligClient(server.url());
		client.addUser("ali", "ali@ajan.test", PASSWORD);
		return client;
	}
}
