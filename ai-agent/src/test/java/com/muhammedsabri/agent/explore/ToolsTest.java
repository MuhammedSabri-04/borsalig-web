// P-13.5 – On iki aracın ve sınırlarının testleri
package com.muhammedsabri.agent.explore;

import static com.muhammedsabri.agent.llm.ScriptedLlm.call;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Call;
import com.muhammedsabri.agent.FakeServer.Reply;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.referee.Finding;

import dev.langchain4j.agent.tool.ToolExecutionRequest;

class ToolsTest {

	private static final String CLOSED_MARKET = "[{\"code\":\"BIST\",\"open\":false,\"openTime\":\"10:00:00\","
			+ "\"closeTime\":\"18:00:00\",\"commissionRate\":0.002}]";

	private final FakeBorsalig borsalig = new FakeBorsalig();
	private final List<Finding> suspicions = new ArrayList<>();
	// Doluysa bu adres için sahte uygulamanın yerine bu cevap döner.
	private String path = "";
	private Reply reply;
	private FakeServer server;
	private World world;
	private Tools tools;

	@BeforeEach
	void start() throws Exception {
		server = new FakeServer(this::answer);
		world = World.start(server.url(), "sifre", 2);
		tools = new Tools(world, Requirements.read(RequirementsTest.FILE), suspicions);
	}

	@AfterEach
	void stop() {
		server.close();
	}

	@Test
	@DisplayName("NFR-CI-06 LLM'e tam 12 araç verilir, her aracın adı farklıdır")
	void offersTwelveTools() {
		Set<String> names = new HashSet<>();
		tools.specifications().forEach(each -> names.add(each.name()));
		assertEquals(12, tools.specifications().size());
		assertEquals(12, names.size());
	}

	@Test
	@DisplayName("FR-TRD-02 emir aracı varsayılan olarak kişisel portföyü kullanır, cevabın sadece emir alanlarını döner")
	void placesOrder() {
		reply("/api/v1/orders", FakeServer.ok("{\"id\":7,\"status\":\"FILLED\",\"price\":310.0000,\"rejectReason\":null,"
				+ "\"createdAt\":\"2026-12-21T10:00:00\"}"));
		assertEquals("200 {\"id\":7,\"status\":\"FILLED\",\"price\":310.0000}", order("yatirimci2", "THYAO", 5));
		Step step = world.steps().getLast();
		assertEquals("yatirimci2", step.user());
		assertTrue(step.body().contains("\"portfolioId\":" + world.investors().get(1).portfolioId()), step.body());
		assertTrue(step.body().contains("\"side\":\"BUY\",\"type\":\"MARKET\",\"quantity\":5"), step.body());
	}

	@Test
	@DisplayName("FR-TRD-01 ret cevabı LLM'e hata kodu ve mesajıyla döner")
	void explainsRejection() {
		reply("/api/v1/orders", FakeServer.error(422, "2001"));
		assertEquals("422 kod 2001: hata", order("yatirimci1", "THYAO", 5));
	}

	@Test
	@DisplayName("FR-TRD-19 aynı anda verilen emirler tek grupta kaydedilir, 2-5 dışı reddedilir")
	void placesOrdersTogether() {
		Map<String, Object> order = Map.of("user", "yatirimci1", "symbol", "THYAO", "side", "SELL", "quantity", 1);
		assertEquals(2, run("place_orders_together", Map.of("orders", List.of(order, order))).lines().count());
		assertEquals(Set.of(1), new HashSet<>(world.steps().stream().map(Step::together).toList()));
		assertEquals(5, run("place_orders_together", Map.of("orders", List.of(order, order, order, order, order))).lines().count());
		assertRefused(run("place_orders_together", Map.of("orders", List.of(order))), "2-5 emir");
		assertRefused(run("place_orders_together", Map.of("orders", List.of(order, order, order, order, order, order))),
				"2-5 emir");
		assertEquals(7, world.steps().size());
	}

	@Test
	@DisplayName("NFR-TST-01 / NFR-TST-02 fiyat, saat, kuyruk ve lig bitirme araçları doğru test adresine gider")
	void controlsEnvironment() {
		reply("/api/v1/markets", FakeServer.ok(CLOSED_MARKET));
		assertEquals("200 THYAO = 310.5", run("set_price", Map.of("symbol", "THYAO", "price", 310.5)));
		assertEquals("200 saat 2026-12-21T19:00:00, piyasalar: BIST kapalı (10:00:00-18:00:00, komisyon 0.002)",
				run("set_clock", Map.of("time", "2026-12-21T19:00")));
		assertEquals("200 ", run("process_pending_orders", Map.of()));
		assertEquals("200 ", run("finish_league", Map.of("leagueId", 4)));
		assertEquals("200 {}", run("cancel_order", Map.of("user", "yatirimci1", "orderId", "12")));
		assertEquals("200 ", run("get_ranking", Map.of("leagueId", 4.0)));
		assertEquals(List.of("POST /api/test/prices/THYAO?price=310.5", "POST /api/test/clock?now=2026-12-21T19:00:00",
				"POST /api/test/orders/process-pending", "POST /api/test/leagues/4/finish", "POST /api/v1/orders/12/cancel",
				"GET /api/v1/leagues/4/ranking"),
				world.steps().stream().map(step -> step.method() + " " + step.path()).toList());
	}

	@ParameterizedTest
	@CsvSource({ "2026-12-21T09:59:59, geri alınamaz", "2027-12-21T10:00:01, en fazla", "yarın, biçiminde" })
	@DisplayName("NFR-TST-02 saat geri alınamaz ve en fazla bir yıl ilerler")
	void limitsClock(String time, String reason) {
		assertRefused(run("set_clock", Map.of("time", time)), reason);
		assertEquals(List.of(), world.steps());
	}

	@Test
	@DisplayName("NFR-TST-02 ileri alınan saat aynı hedefte eski yerine dönmez")
	void remembersClock() {
		run("set_clock", Map.of("time", "2026-12-22T11:00:00"));
		assertRefused(run("set_clock", Map.of("time", "2026-12-22T10:59:59")), "geri alınamaz");
		assertTrue(run("set_clock", Map.of("time", "2026-12-22T11:00:00")).startsWith("200"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/test/clock?now=2030-01-01T00:00:00", "/api/v1/../test/clock", "/api/v1/%2e%2e/test/clock",
			"/actuator/health", "//baska-site.com/api/v1/orders", "http://baska-site.com/api/v1/orders", "/api/v1/orders;x=1",
			"@baska-site.com/api/v1/" })
	@DisplayName("NFR-SEC-04 / NFR-TST-04 genel istek aracı /api/v1 dışına çıkamaz")
	void refusesOtherAddresses(String path) {
		assertRefused(request("yatirimci1", "POST", path), "/api/v1/ ile başlamalı");
		assertEquals(List.of(), world.steps());
	}

	@ParameterizedTest
	@CsvSource({ "admin, PUT, /api/v1/admin/roles/3/permissions", "yonetici, POST, /api/v1/admin/markets",
			"izleyici, PUT, /api/v1/users/me", "admin, DELETE, /api/v1/admin/users/5" })
	@DisplayName("NFR-TST-03 / FR-ROLE-02 hazır kullanıcılar yazma isteği atamaz: ortak kayıtlar değişmesin")
	void readyUsersOnlyRead(String user, String method, String path) {
		assertRefused(request(user, method, path), "sadece GET");
		assertEquals(List.of(), world.steps());
		assertTrue(request(user, "GET", path).startsWith("200"));
	}

	@Test
	@DisplayName("NFR-API-09 genel istek aracı gövdeyi olduğu gibi gönderir, nesne gelirse JSON'a çevirir")
	void sendsBody() {
		run("http_request", Map.of("user", "yatirimci1", "method", "POST", "path", "/api/v1/leagues", "body", "{bozuk"));
		run("http_request", Map.of("user", "misafir", "method", "POST", "path", "/api/v1/leagues", "body", Map.of("a", 1)));
		assertEquals(List.of("{bozuk", "{\"a\":1}"), world.steps().stream().map(Step::body).toList());
		assertRefused(request("yatirimci1", "GET", "/api/v1/instruments?search=a b"), "Illegal character");
	}

	@Test
	@DisplayName("NFR-SEC-02 şifre, token ve anahtar LLM'e giden hiçbir metinde yoktur")
	void hidesSecrets() {
		reply("/api/v1/leagues", new Reply(200, "{\"data\":{\"token\":\"cok-gizli\",\"password\":\"sifre\"}}"));
		assertEquals("200 {\"token\":\"***\",\"password\":\"***\"}", request("yatirimci1", "GET", "/api/v1/leagues"));
		String all = tools.describeWorld() + tools.specifications();
		assertFalse(all.contains("sifre") || all.contains("token-"), all);
	}

	@Test
	@DisplayName("NFR-CI-06 uzun cevap 1.500 karakterde kesilir")
	void shortensAnswers() {
		reply("/api/v1/leagues", FakeServer.ok("\"" + "x".repeat(5_000) + "\""));
		String answer = request("yatirimci1", "GET", "/api/v1/leagues");
		assertTrue(answer.length() < 1_530 && answer.endsWith("(kısaltıldı)"), answer.length() + "");
	}

	@Test
	@DisplayName("FR-PRT-03 portföy aracı bekleyen emirleri de okur, başkasının portföyünde ret kodunu döner")
	void readsPortfolio() {
		assertTrue(run("get_portfolio", Map.of("user", "yatirimci1")).endsWith("bekleyen emirler: []"));
		reply("/api/v1/orders?status=PENDING&portfolioId=" + world.investors().getFirst().portfolioId(),
				FakeServer.ok("{\"content\":[{\"id\":7,\"status\":\"PENDING\",\"createdAt\":\"x\"}]}"));
		assertTrue(run("get_portfolio", Map.of("user", "yatirimci1"))
				.endsWith("bekleyen emirler: [{\"id\":7,\"status\":\"PENDING\"}]"));
		reply("/api/v1/portfolios/" + world.investors().get(1).portfolioId(), FakeServer.error(403, "1006"));
		assertEquals("403 kod 1006: hata", run("get_portfolio",
				Map.of("user", "yatirimci1", "portfolioId", world.investors().get(1).portfolioId())));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"olmayan_arac  | {}                                                                   | adında araç yok",
			"place_order   | {bozuk                                                               | user parametresi eksik",
			"place_order   | {\"user\":\"admin\"}                                                 | user şunlardan biri olmalı",
			"place_order   | {\"user\":\"yatirimci1\",\"symbol\":\"XYZ\"}                         | XYZ diye bir varlık yok",
			"place_order   | {\"user\":\"yatirimci1\",\"symbol\":\"THYAO\",\"quantity\":1.5}      | quantity tam sayı olmalı",
			"place_order   | {\"user\":\"yatirimci1\",\"symbol\":\"THYAO\",\"quantity\":9999999999} | http_request ile dene",
			"place_order   | {\"user\":\"yatirimci1\",\"symbol\":\"THYAO\",\"quantity\":1,\"side\":\"AL\"} | [BUY, SELL]",
			"set_price     | {\"symbol\":\"THYAO\",\"price\":\"1&now=2\"}                         | price bir sayı olmalı",
			"finish_league | {\"leagueId\":\"1/../2\"}                                            | leagueId tam sayı olmalı",
			"get_requirement | {\"requirement\":\"FR-TRD-99\"}                                    | numaralı gereksinim yok",
			"http_request  | {\"user\":\"yatirimci1\",\"method\":\"TRACE\"}                       | method şunlardan biri" })
	@DisplayName("NFR-CI-06 hatalı araç adı ve parametresi ajanı çökertmez, neyin yanlış olduğu LLM'e döner")
	void explainsWrongCalls(String tool, String arguments, String reason) {
		assertRefused(tools.run(ToolExecutionRequest.builder().name(tool).arguments(arguments).build()), reason);
		assertEquals(List.of(), world.steps());
	}

	@Test
	@DisplayName("NFR-CI-06 LLM'in şüphesi sarı bulgu olur; istek atılmadan ve uydurma numarayla şüphe bildirilemez")
	void recordsSuspicion() {
		Map<String, String> suspicion = Map.of("requirement", "FR-TRD-08", "expected", "400", "actual", "200");
		assertRefused(run("report_suspicion", suspicion), "Önce dene");
		order("yatirimci1", "THYAO", 1);
		assertEquals("Kaydedildi", run("report_suspicion", suspicion));
		run("report_suspicion", suspicion);
		assertRefused(run("report_suspicion", Map.of("requirement", "FR-X-1", "expected", "a", "actual", "b")), "yok");
		assertEquals(List.of(Finding.yellow("FR-TRD-08", "400", "200", world.steps().getLast().toString())), suspicions);
		run("report_suspicion", Map.of("requirement", "FR-TRD-01", "expected", "422", "actual", "200"));
		assertEquals(2, suspicions.size());
	}

	@Test
	@DisplayName("FR-TRD-08 gereksinim aracı kuralın tam metnini döner")
	void readsRequirement() {
		String answer = run("get_requirement", Map.of("requirement", "FR-TRD-01"));
		assertTrue(answer.startsWith("FR-TRD-01 Yetersiz bakiyeyle alım reddedilir") && answer.contains("1.002"), answer);
	}

	private Reply answer(Call call) {
		return call.path().equals(path) ? reply : borsalig.apply(call);
	}

	private void reply(String path, Reply reply) {
		this.path = path;
		this.reply = reply;
	}

	private String run(String tool, Map<String, ?> arguments) {
		return tools.run(call(tool, arguments));
	}

	private String order(String user, String symbol, int quantity) {
		return run("place_order", Map.of("user", user, "symbol", symbol, "side", "BUY", "quantity", quantity));
	}

	private String request(String user, String method, String path) {
		return run("http_request", Map.of("user", user, "method", method, "path", path));
	}

	private static void assertRefused(String answer, String reason) {
		assertTrue(answer.startsWith("HATA: ") && answer.contains(reason), answer);
	}
}
