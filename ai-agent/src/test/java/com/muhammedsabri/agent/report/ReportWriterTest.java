// P-13.6 – Raporun testleri
package com.muhammedsabri.agent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.analysis.LogAnalyst.Diagnosis;
import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.analysis.MissingTests.Gap;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Exploration;
import com.muhammedsabri.agent.explore.Goal;
import com.muhammedsabri.agent.explore.GoalResult;
import com.muhammedsabri.agent.explore.GoalResult.End;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.ToolCall;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.scenario.ScenarioResult;

class ReportWriterTest {

	private static final Goal GOAL = new Goal(new Requirement("FR-TRD-27", "Blokaj çözülür", "`ORDER_CANCEL`", "Kriter", ""),
			"Emri iptal et", true);
	private static final Finding RED = Finding.red("INV-01", "bloke = 0", "250.25", "2. ali POST /api/v1/orders → 200")
			.withRepeat("tekrarlandı");
	private static final Finding YELLOW = Finding.yellow("FR-ALR-05", "çalar", "çalmadı", "1. ali GET /api/v1/alerts → 200");

	@TempDir
	private Path dir;
	private final Report report = new Report();

	@BeforeEach
	void start() {
		report.started(ChangedCode.none("--base-sha verilmedi"), ScriptedLlm.gateway(5, new ScriptedLlm()));
	}

	@Test
	@DisplayName("NFR-CI-08 temiz çalışmanın sayfası sonuç cümlesiyle başlar; senaryolar, denenenler ve eksik testler okunur")
	void writesCleanRun() {
		report.add(scenario("Alım ve satım", List.of()));
		report.add(goal(List.of(), "Blokaj çözüldü"));
		report.missingTests(new MissingTests(List.of("NFR-API-09 500 dönmez"), List.of("RootEntityTest#format"),
				List.of(new Gap("FR-TRD-01", "Emir saklanır", "Kayıt denenmiyor"), new Gap("FR-LGE-01", "Kod üretilir", "")), null));
		report.exploration(new Exploration(List.of(), List.of(GOAL), null, "Süre doldu"));
		String page = page();
		assertTrue(page.startsWith("## ✅ Kesin hata bulunmadı, deploy devam edebilir\n\n1 sabit senaryo, 1 AI hedefi, 4 istek, "),
				page);
		assertTrue(page.contains("| ✅ | Alım ve satım | INV-01, FR-TRD-02 | 2 | 1,5 sn |\n"), page);
		assertTrue(page.contains("**✅ FR-TRD-27 Blokaj çözülür** (tamamlandı, 2 istek, 2,0 sn)\n\nHedef: Emri iptal et\n"), page);
		assertTrue(page.contains("Ajanın yorumu (kanıt değildir, yaptığı aşağıdadır): Blokaj çözüldü"), page);
		assertTrue(page.contains("<summary>1 araç çağrısı ve cevapları</summary>\n\n```text\ncancel_order {} → 200\n```\n"), page);
		assertTrue(page.contains("Keşif durdu: Süre doldu\n\nSırası gelmeyen hedefler: FR-TRD-27 Blokaj çözülür"), page);
		assertTrue(page.contains("geçmeyen gereksinim: NFR-API-09 500 dönmez\n- Adında gereksinim numarası olmayan test: 1\n"), page);
		assertTrue(page.contains("| FR-TRD-01 | Emir saklanır | Kayıt denenmiyor |\n| FR-LGE-01 | Kod üretilir | – |\n"), page);
		assertTrue(page.contains("| Model1 (model) | 0 | 0 | 0 |\n"), page);
		assertTrue(page.contains("<summary>Numarasız testler</summary>\n\n```text\nRootEntityTest#format\n```"), page);
		assertTrue(page.contains("Son değişiklik bilinmiyor: --base-sha verilmedi\n"), page);
		assertFalse(page.contains("Kesin hatalar") || page.contains("Şüpheler") || page.contains("AI keşfi yapılamadı"), page);
	}

	@Test
	@DisplayName("NFR-CI-06 / NFR-CI-08 kesin hatada sonuç cümlesi \"deploy durduruldu\" der; bulgu, neden, log ve adımlar yazar")
	void writesRedRun() {
		report.add(goal(List.of(RED, YELLOW), ""));
		assertTrue(report.hasRed());
		report.diagnosis(new Diagnosis("cancel blokajı çözmüyor", null, List.of("ERROR satırı")));
		String page = page();
		assertTrue(page.startsWith("## ❌ 1 kesin hata bulundu, deploy durduruldu, 1 şüphe var\n"), page);
		assertTrue(page.contains("| FR-TRD-27 Blokaj çözülür | INV-01 | bloke = 0 | 250.25 | 2. ali POST /api/v1/orders → 200 | "
				+ "tekrarlandı |\n"), page);
		assertTrue(page.contains("**Olası neden (LLM'in yorumu, kanıt değildir):** cancel blokajı çözmüyor"), page);
		assertTrue(page.contains("```text\nERROR satırı\n```"), page);
		assertTrue(page.contains("adımlar: FR-TRD-27 Blokaj çözülür</summary>\n\n```text\n1. ali GET /api/v1/orders → 200\n2. ali "),
				page);
		assertTrue(page.indexOf("Kesin hatalar") < page.indexOf("Şüpheler"), page);
		assertTrue(page.contains("| FR-TRD-27 Blokaj çözülür | FR-ALR-05 | çalar | çalmadı | 1. ali GET /api/v1/alerts → 200 | – |"),
				page);
	}

	@Test
	@DisplayName("NFR-CI-07 / NFR-CI-08 değişen alanlar ve bırakılan modelin nedeni sayfada yazar")
	void writesChangesAndAbandonedModel() {
		LlmGateway llm = ScriptedLlm.gateway(5, new ScriptedLlm().goesDown(), new ScriptedLlm());
		llm.ask("sistem", "soru");
		report.started(ChangedCode.of("diff --git a/x b/x\n+++ b/src/main/java/OrderServiceImpl.java\n+x\n"), llm);
		report.add(goal(List.of(), ""));
		assertTrue(page().contains("kodu değişen alanlar: TRD\n"), page());
		assertTrue(page().contains("Bırakılan model: Model1 (model): 404 model yok\n"), page());
	}

	@Test
	@DisplayName("NFR-CI-06 şüphe tek başına deploy'u durdurmaz")
	void suspicionIsNotRed() {
		report.add(goal(List.of(YELLOW), ""));
		assertFalse(report.hasRed());
		assertTrue(page().startsWith("## ✅ Kesin hata bulunmadı, deploy devam edebilir, 1 şüphe var\n"), page());
		assertTrue(page().contains("**🟡 FR-TRD-27"), page());
	}

	@Test
	@DisplayName("NFR-CI-07 LLM kullanılamadıysa sayfanın en üstünde \"AI keşfi yapılamadı\" ve nedeni yazar")
	void putsUnavailableFirst() {
		report.exploration(new Exploration(List.of(), List.of(), "Gemini: 503; Groq: 429", null));
		report.addStart(List.of(RED));
		report.diagnosis(new Diagnosis("", "Gemini: 503", List.of()));
		report.missingTests(new MissingTests(List.of(), List.of(), List.of(), "Gemini: 503"));
		String page = page();
		assertTrue(page.startsWith("> ⚠️ **AI keşfi yapılamadı:** Gemini: 503; Groq: 429."), page);
		assertTrue(page.contains("\n\n## ❌ 1 kesin hata bulundu, deploy durduruldu\n"), page);
		assertTrue(page.contains("| Başlangıç durumu | INV-01 |"), page);
		assertTrue(page.contains("**Olası neden:** LLM'e sorulamadı, Gemini: 503\n"), page);
		assertTrue(page.contains("Bu adımlarda loga bir şey yazılmamış."), page);
		assertTrue(page.contains("geçmeyen gereksinim: yok\n") && page.contains("Denenmeyen durumlar aranamadı: Gemini: 503"), page);
	}

	@Test
	@DisplayName("NFR-CI-08 yarıda kalan çalışmada neden ve o ana kadarki sonuçlar yazar")
	void writesFailedRun() {
		Report early = new Report();
		early.failed("GEMINI_API_KEY geçersiz");
		assertTrue(new ReportWriter(new Mask(Map.of())).markdown(early).startsWith("## ❌ AI test ajanı çalışmasını bitiremedi, "
				+ "deploy durduruldu\n\n**Neden bitiremedi:** GEMINI_API_KEY geçersiz\n"));
		report.add(scenario("Alım ve satım", List.of(RED)));
		report.failed("Uygulamadan cevap alınamadı");
		assertTrue(page().startsWith("## ❌ AI test ajanı çalışmasını bitiremedi, deploy durduruldu, 1 kesin hata var\n"), page());
		assertTrue(page().contains("| ❌ | Alım ve satım |"), page());
	}

	@Test
	@DisplayName("NFR-CI-08 | işareti, satır sonu, HTML ve ``` tabloyu ve sayfayı bozmaz; uzun liste kısalır")
	void escapesText() {
		report.add(scenario("Alım", List.of(Finding.red("INV-01", "a|b", "ilk\nikinci <img src=x>", "x"))));
		report.add(new GoalResult(GOAL, End.DONE, "", List.of(), IntStream.range(0, 45)
				.mapToObj(i -> new ToolCall("arac" + i, "{}", "```")).toList(), List.of(), 1, 1));
		String page = page();
		assertTrue(page.contains("| Alım | INV-01 | a\\|b | ilk ikinci &lt;img src=x> | x | – |\n"), page);
		assertTrue(page.contains("```text\n… önceki 5 satır ai-report.json'da\narac5 {} → '''\n"), page);
		assertFalse(page.contains("arac4 "), page);
	}

	@Test
	@DisplayName("NFR-CI-08 / NFR-SEC-02 ai-report.json bütün adımları içerir, iki dosyada da sır yoktur, özet sona eklenir")
	void writesFiles() throws Exception {
		report.add(scenario("Alım", List.of(RED)));
		report.add(goal(List.of(YELLOW), "şifre cok-gizli, token eyJhbGci.eyJzdWIi.imza, {\"hostName\" : \"Alinin-Bilgisayari\"}"));
		report.missingTests(new MissingTests(List.of(), List.of(), List.of(new Gap("FR-TRD-01", "alıntı", "durum")), null));
		Path json = dir.resolve("ai-report.json");
		Path summary = Files.writeString(dir.resolve("ozet.md"), "önceki adım\n");
		new ReportWriter(new Mask(Map.of("GROQ_API_KEY", "cok-gizli", "DB_PASSWORD", " "))).write(report, 1, json, summary);

		assertTrue(Files.readString(summary).startsWith("önceki adım\n## ❌ 1 kesin hata"), Files.readString(summary));
		for (Path file : List.of(json, summary)) {
			assertTrue(Files.readString(file).contains("şifre ***, token ***"), Files.readString(file));
			assertFalse(Files.readString(file).contains("Alinin"), Files.readString(file));
		}
		JsonNode written = Json.parse(Files.readString(json));
		assertEquals(1, written.path("exitCode").asInt());
		assertEquals("INV-01", written.at("/red/0/findings/0/rule").asText());
		assertEquals("FR-ALR-05", written.at("/yellow/0/findings/0/rule").asText());
		assertEquals("/api/v1/orders", written.at("/scenarios/0/steps/1/path").asText());
		assertEquals("2026-12-27T11:00:00Z", written.at("/scenarios/0/steps/1/at").asText());
		assertEquals("{\"no\":\"FR-TRD-27\",\"title\":\"Blokaj çözülür\"}", written.at("/goals/0/goal/requirement").toString());
		assertEquals("cancel_order", written.at("/goals/0/calls/0/tool").asText());
		assertEquals("durum", written.at("/missingTests/gaps/0/missing").asText());
		assertEquals("Model1", written.at("/models/0/provider").asText());

		Path other = dir.resolve("ozetsiz.json");
		new ReportWriter(new Mask(Map.of())).write(new Report(), 2, other, null);
		assertEquals(2, Json.parse(Files.readString(other)).path("exitCode").asInt());
	}

	private String page() {
		return new ReportWriter(new Mask(Map.of())).markdown(report);
	}

	private static ScenarioResult scenario(String name, List<Finding> findings) {
		return new ScenarioResult(name, List.of("INV-01", "FR-TRD-02"), findings, steps(), 1_500);
	}

	private static GoalResult goal(List<Finding> findings, String conclusion) {
		return new GoalResult(GOAL, End.DONE, conclusion, findings, List.of(new ToolCall("cancel_order", "{}", "200")), steps(), 2,
				2_000);
	}

	private static List<Step> steps() {
		return List.of(step(1, "GET"), step(2, "POST"));
	}

	private static Step step(int no, String method) {
		Request request = new Request("ali", method, "/api/v1/orders", null);
		return new Step(no, "ali", method, request.path(), null, 200, "{}", "2026-12-27T11:00:00Z", 5, null, null, request);
	}
}
