// P-13.3 – Senaryo çalıştırıcı ve denetim kuralları testleri
package com.muhammedsabri.agent.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.referee.Finding;

class ScenarioRunnerTest {

	private final FakeBorsalig borsalig = new FakeBorsalig();
	private final List<ScenarioResult> announced = new ArrayList<>();
	private FakeServer server;
	private int plays;

	@BeforeEach
	void open() throws Exception {
		server = new FakeServer(borsalig);
	}

	@AfterEach
	void close() {
		server.close();
	}

	@Test
	@DisplayName("NFR-CI-06 hatasız senaryo bir kez çalışır ve yeşildir")
	void cleanScenarioRunsOnce() {
		ScenarioResult result = run(stage -> stage.setPrice("THYAO", "100"));

		assertFalse(result.isRed());
		assertEquals(1, plays);
		assertEquals(1, result.steps().size(), "Hazırlık istekleri senaryonun adımı değildir");
		assertEquals(List.of(result), announced);
	}

	@Test
	@DisplayName("NFR-CI-06 hata bulununca senaryo temiz bir başlangıçla bir kez daha çalışır: tekrarlandı")
	void repeatsFinding() {
		ScenarioResult result = run(stage -> stage.expect(false, "FR-TRD-02", "100", "99"));

		assertTrue(result.isRed());
		assertEquals(2, plays);
		assertEquals("tekrarlandı", result.findings().getFirst().repeat());
		assertEquals(2, server.calls().stream().filter(call -> call.path().equals("/api/v1/auth/register")).count());
	}

	@Test
	@DisplayName("NFR-CI-06 ikinci denemede çıkmayan hata da kırmızı kalır: tekrarlanamadı")
	void keepsFlakyFindingRed() {
		// İkinci denemede başka bir kural kırılır: ilk bulgu tekrarlanmış sayılmaz.
		ScenarioResult result = run(stage -> stage.expect(false, plays == 1 ? "INV-02" : "INV-05", "100", "99"));

		assertTrue(result.isRed());
		assertEquals("tekrarlanamadı", result.findings().getFirst().repeat());
		assertTrue(result.toString().startsWith("✗ Deneme"), result.toString());
		assertTrue(result.findings().getFirst().toString().endsWith("tekrarlanamadı"), result.findings().toString());
	}

	@Test
	@DisplayName("NFR-CI-06 beklenen değer tutmayınca senaryo orada durur, sonraki istekler atılmaz")
	void stopsAtFirstMismatch() {
		ScenarioResult result = run(stage -> {
			stage.act("FR-TRD-01", 422, "yatirimci1", "GET", "/api/v1/orders?portfolioId=21", null);
			stage.setPrice("THYAO", "100");
		});

		assertEquals(1, result.steps().size());
		Finding finding = result.findings().getFirst();
		assertEquals("FR-TRD-01", finding.rule());
		assertTrue(finding.expected().endsWith("→ 422") && finding.actual().startsWith("200 "), finding.toString());
	}

	@Test
	@DisplayName("NFR-SEC-05 bağımsız denemeler ilk hatada durmaz, hepsi raporlanır")
	void probesDoNotStop() {
		ScenarioResult result = run(stage -> {
			stage.probe("INV-08", 403, "izleyici", "DELETE", "/api/v1/a", null);
			stage.probe("INV-08", 200, "izleyici", "DELETE", "/api/v1/b", null);
			stage.probe("INV-07", 403, "izleyici", "DELETE", "/api/v1/c", null);
		});

		assertEquals(List.of("INV-08", "INV-07"), result.findings().stream().map(Finding::rule).toList());
	}

	@Test
	@DisplayName("INV-01 senaryonun beklemediği bozulmayı durumu değiştiren istekten sonra hakem bulur")
	void refereeWatchesEveryChange() {
		ScenarioResult result = run(stage -> {
			borsalig.cash = "-5.00";
			stage.setPrice("THYAO", "100");
		});
		assertTrue(result.findings().stream().anyMatch(finding -> finding.rule().equals("INV-01")), result.findings().toString());
	}

	@Test
	@DisplayName("NFR-API-07 tutar sayı olarak karşılaştırılır, eksik alan ve metin olarak dönen tutar hatadır")
	void comparesMoney() {
		assertFalse(run(stage -> stage.expectMoney("X", "", "10", node("{\"cash\":10.00}"), "cash")).isRed());
		assertTrue(run(stage -> stage.expectMoney("X", "", "10", node("{\"cash\":10.01}"), "cash")).isRed());
		assertTrue(run(stage -> stage.expectMoney("X", "", "10", node("{\"cash\":\"10.00\"}"), "cash")).isRed());
		assertEquals("alan yok",
				run(stage -> stage.expectMoney("X", "", "10", node("{}"), "cash")).findings().getFirst().actual());
	}

	private static JsonNode node(String json) {
		return Json.parse(json);
	}

	private ScenarioResult run(Consumer<Stage> steps) {
		plays = 0;
		borsalig.cash = "100000.00";
		FixedScenario scenario = new FixedScenario() {

			@Override
			public String name() {
				return "Deneme";
			}

			@Override
			public List<String> rules() {
				return List.of("INV-01");
			}

			@Override
			public int investors() {
				return 1;
			}

			@Override
			public void play(Stage stage) {
				plays++;
				steps.accept(stage);
			}
		};
		return new ScenarioRunner(server.url(), "sifre").run(List.of(scenario), announced::add).getFirst();
	}
}
