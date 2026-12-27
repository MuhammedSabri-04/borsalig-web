// P-13.3 – Yetki (9) ve bozuk istek (10) senaryolarının testleri
package com.muhammedsabri.agent.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Call;
import com.muhammedsabri.agent.FakeServer.Reply;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.referee.Finding;

class ProbeScenariosTest {

	private static final String VIEWER_PERMISSIONS = "/api/v1/admin/roles/4/permissions";

	private final GuardedBorsalig borsalig = new GuardedBorsalig();
	private FakeServer server;

	@BeforeEach
	void open() throws Exception {
		server = new FakeServer(borsalig);
	}

	@AfterEach
	void close() {
		server.close();
	}

	@Test
	@DisplayName("INV-08 / NFR-SEC-03 yetkiler doğruysa senaryo yeşildir, yetkisi olmayan her rol denenir")
	void permissionsHold() {
		ScenarioResult result = run(new PermissionScenario());

		assertFalse(result.isRed(), result.findings().toString());
		// ORDER_CREATE sadece Yatırımcı'dadır: diğer üç rol ve girişsiz istek denenir.
		assertEquals(Set.of("misafir → 401", "admin → 403", "yonetici → 403", "izleyici → 403"),
				result.steps().stream().filter(step -> step.path().equals("/api/v1/orders") && step.method().equals("POST"))
						.map(step -> step.user() + " → " + step.status()).collect(Collectors.toSet()));
	}

	@Test
	@DisplayName("INV-08 yetki kontrolü unutulan endpoint, isteği geçen rolle birlikte raporlanır")
	void findsMissingPermission() {
		borsalig.unguarded = "GET /api/v1/admin/reports";
		ScenarioResult result = run(new PermissionScenario());

		assertEquals(Set.of("izleyici GET /api/v1/admin/reports → 403", "yatirimci1 GET /api/v1/admin/reports → 403"),
				result.findings().stream().map(Finding::expected).collect(Collectors.toSet()));
	}

	@Test
	@DisplayName("NFR-SEC-03 girişsiz açık kalan endpoint raporlanır")
	void findsOpenEndpoint() {
		borsalig.open = "GET /api/v1/markets";
		assertEquals(List.of("NFR-SEC-03"),
				run(new PermissionScenario()).findings().stream().map(Finding::rule).toList());
	}

	@Test
	@DisplayName("INV-08 tabloda olmayan yeni endpoint senaryoyu kırar, mesaj eklenecek satırı söyler")
	void demandsRowForNewEndpoint() {
		borsalig.documented.add("PATCH /api/v1/yeni/{id}");
		Finding finding = run(new PermissionScenario()).findings().getFirst();

		assertEquals("INV-08", finding.rule());
		assertTrue(finding.actual().contains("row(\"PATCH\", \"/api/v1/yeni/{id}\""), finding.actual());
	}

	@Test
	@DisplayName("FR-ROLE-04 alınan yetki hemen geçerli olmazsa bulgu yazılır ve yetki yine de geri verilir")
	void givesPermissionBack() {
		borsalig.permissionChangeWorks = false;
		ScenarioResult result = run(new PermissionScenario());

		assertEquals("FR-ROLE-04", result.findings().getFirst().rule());
		assertEquals("[\"LEAGUE_READ\"]", lastViewerPermissions());
	}

	@Test
	@DisplayName("FR-ROLE-04 geri verilen yetki de hemen geçerli olmalıdır")
	void restoredPermissionWorks() {
		List<Integer> statuses = run(new PermissionScenario()).steps().stream()
				.filter(step -> step.path().equals("/api/v1/leagues?scope=all")).map(step -> step.status()).toList();
		assertEquals(List.of(403, 200), statuses, "Yetki yokken ve geri verildikten sonra");
	}

	@Test
	@DisplayName("NFR-API-06 Swagger okunamazsa ya da boşsa ajan durur, senaryo sessizce yeşil olmaz")
	void emptySwaggerStopsAgent() {
		borsalig.documented.clear();
		assertThrows(AgentException.class, () -> run(new PermissionScenario()));
		assertThrows(AgentException.class, () -> run(new BrokenRequestScenario()));
	}

	@Test
	@DisplayName("NFR-API-09 bozuk isteğe 5xx dönen endpoint, adres başına bir kez raporlanır")
	void findsServerError() {
		borsalig.crashesOn = "a\\u0000b";
		ScenarioResult result = run(new BrokenRequestScenario());

		assertTrue(result.isRed());
		assertEquals(Set.of("NFR-API-09"), result.findings().stream().map(Finding::rule).collect(Collectors.toSet()));
		assertEquals(1, result.findings().stream()
				.filter(finding -> finding.expected().equals("yatirimci1 POST /api/v1/orders 5xx dönmez")).count());
	}

	@Test
	@DisplayName("NFR-API-09 her alan ve sorgu parametresi bozulur, sağlam uygulamada bulgu yoktur")
	void breaksEveryPart() {
		ScenarioResult result = run(new BrokenRequestScenario());

		assertFalse(result.isRed(), result.findings().toString());
		// 5 alan × 7 bozuk değer + 3 bozuk gövde.
		assertEquals(38, result.steps().stream()
				.filter(step -> step.path().equals("/api/v1/orders") && step.method().equals("POST")).count());
		Set<String> queries = result.steps().stream().map(step -> step.path())
				.filter(path -> path.startsWith("/api/v1/markets?")).map(path -> path.replaceAll("a{100,}", "UZUN"))
				.collect(Collectors.toCollection(TreeSet::new));
		assertEquals(Set.of("/api/v1/markets?page=0", "/api/v1/markets?page=-1", "/api/v1/markets?page=9223372036854775808",
				"/api/v1/markets?page=abc", "/api/v1/markets?page=UZUN", "/api/v1/markets?page=a%00b"), queries);
	}

	@Test
	@DisplayName("NFR-TST-06 bozuk istekler hazır kullanıcıları ve rolleri değiştirmez: yönetim adreslerinde id'ler var olmayandır")
	void leavesReadyUsersAlone() {
		Set<String> ids = run(new BrokenRequestScenario()).steps().stream().map(step -> step.path())
				.filter(path -> path.matches("/api/v1/admin/(users|roles)/.*")).map(path -> path.split("/")[5])
				.collect(Collectors.toSet());
		assertEquals(Set.of("0", "-1", "9223372036854775808", "abc", "999999999"), ids);
	}

	private String lastViewerPermissions() {
		return Json.parse(server.calls().stream().filter(call -> call.path().equals(VIEWER_PERMISSIONS)).toList().getLast()
				.body()).path("permissions").toString();
	}

	private ScenarioResult run(FixedScenario scenario) {
		return new ScenarioRunner(server.url(), "sifre").run(List.of(scenario), result -> {
		}).getFirst();
	}

	// Tablodaki yetkileri uygulayan sahte uygulama. Var olmayan id'ye yetkili istek 404 alır.
	private class GuardedBorsalig implements Function<Call, Reply> {

		private final FakeBorsalig rest = new FakeBorsalig();
		private final List<String> documented = new ArrayList<>(EndpointTable.ALL.stream().map(Endpoint::toString).toList());
		private final Map<String, Set<String>> codes = new HashMap<>(EndpointTable.CODES_BY_USER);
		private String unguarded;
		private String open;
		private String crashesOn = "yok";
		private boolean permissionChangeWorks = true;

		@Override
		public Reply apply(Call call) {
			if (call.path().equals("/v3/api-docs")) {
				return new Reply(200, "{\"paths\":{" + documented.stream().map(each -> each.split(" ")).collect(Collectors
						.groupingBy(each -> each[1], Collectors.mapping(each -> "\"" + each[0].toLowerCase()
								+ "\":{\"parameters\":[{\"name\":\"id\",\"in\":\"path\"}"
								+ (each[1].equals("/api/v1/markets") ? ",{\"name\":\"page\",\"in\":\"query\"}" : "") + "]}",
								Collectors.joining(","))))
						.entrySet().stream().map(each -> "\"" + each.getKey() + "\":{" + each.getValue() + "}")
						.collect(Collectors.joining(",")) + "}}");
			}
			if (call.body().contains(crashesOn)) {
				return FakeServer.error(500, "9999");
			}
			if (call.path().equals(VIEWER_PERMISSIONS) && permissionChangeWorks) {
				codes.put(World.VIEWER, Json.parse(call.body()).path("permissions").valueStream().map(each -> each.asText())
						.collect(Collectors.toSet()));
			}
			if (call.path().equals("/api/v1/leagues?scope=all")) {
				return codes.get(World.VIEWER).contains("LEAGUE_READ") ? FakeServer.ok("[]") : FakeServer.error(403, "1006");
			}
			Endpoint endpoint = EndpointTable.ALL.stream()
					.filter(each -> each.method().equals(call.method()) && each.address().equals(call.path())).findFirst()
					.orElse(null);
			if (endpoint != null && !endpoint.toString().equals(open) && !endpoint.isOpen() && call.token() == null) {
				return FakeServer.error(401, "1005");
			}
			if (endpoint != null && endpoint.needsCode() && !endpoint.toString().equals(unguarded)
					&& !codes.get(userOf(call)).contains(endpoint.access())) {
				return FakeServer.error(403, "1006");
			}
			if (call.path().equals("/api/v1/admin/roles")) {
				return FakeServer.ok("[{\"id\":1,\"name\":\"ADMIN\"},{\"id\":4,\"name\":\"VIEWER\"}]");
			}
			if (call.path().contains("999999999")) {
				return FakeServer.error(404, "1004");
			}
			return rest.apply(call);
		}

		// "token-3" üçüncü girişin token'ıdır, kimin girdiği o isteğin e-postasından anlaşılır.
		private String userOf(Call call) {
			List<Call> logins = server.calls().stream().filter(each -> each.path().equals("/api/v1/auth/login")).toList();
			String email = Json.parse(logins.get(Integer.parseInt(call.token().substring(6)) - 1).body()).path("email").asText();
			return Map.of("admin@borsalig.test", World.ADMIN, "manager@borsalig.test", World.MANAGER, "viewer@borsalig.test",
					World.VIEWER).getOrDefault(email, EndpointTable.INVESTOR);
		}
	}
}
