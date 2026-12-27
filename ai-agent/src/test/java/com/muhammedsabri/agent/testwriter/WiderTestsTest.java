// P-13.9 – "Bu bozmayı integration testi zaten yakalıyor mu" sorusunun testleri: sahte LLM ile
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.llm.ScriptedLlm;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;

class WiderTestsTest {

	private static final CodeGap GAP = new CodeGap("com.muhammedsabri.service.impl.SectorServiceImpl", "save",
			List.of(new Mutant(3, "removed call to com/muhammedsabri/model/Sector::setName", false),
					new Mutant(4, "replaced return value with null for com/muhammedsabri/service/impl/SectorServiceImpl::save", true)),
			false);

	@TempDir
	private Path project;

	@BeforeEach
	void writeProject() throws IOException {
		write("docs/requirements.md", """
				| FR-MKT-09 | Sektör eklenir | `MARKET_MANAGE` | Ad benzersizdir (409) | — |
				| FR-TRD-01 | Yetersiz bakiye | `ORDER_CREATE` | 422 | — |
				""");
		write("src/main/java/com/muhammedsabri/service/impl/SectorServiceImpl.java", """
				class SectorServiceImpl {
					DtoSector save(Sector sector, DtoSectorIU request) {
						sector.setName(request.name());
						return DtoSector.from(sector);
					}
					void baskaMetot() { }
				}
				""");
		test("integration/MarketControllerTest", "", "FR-MKT-09 piyasa", "piyasaKodu();");
		test("integration/SectorControllerTest", "", "FR-MKT-09 sektör eklenir",
				"send(sectorJson(\"A\"))\n.andExpect(jsonPath(\"$.data.name\").value(\"A\"));");
	}

	@Test
	@DisplayName("NFR-CI-09 LLM bozmaları, bozulan metodu ve alanın integration, E2E ve API testlerinin kodunu görür, unit testleri görmez")
	void givesCode() throws Exception {
		test("e2e/MarketFlowTest", "", "FR-MKT-09 ekranda eklenir", "ekranKodu();");
		test("ai/FrMkt09ApiTest", " extends AuthIntegrationTest", "FR-MKT-09 ajanın API testi", "ajaninApiKodu();");
		test("ai/SectorUnitTest", "", "FR-MKT-09 ajanın unit testi", "gizliAjanKodu();");
		test("unit/service/SectorServiceImplTest", "", "FR-MKT-09 unit", "gizliUnitKodu();");
		test("integration/OrderControllerTest", "", "FR-TRD-01 emir", "gizliEmirKodu();");
		test("integration/SectorHugeTest", "", "FR-MKT-09 çok uzun", "gizliUzunKod(); String x = \"" + "x".repeat(50_000) + "\";");
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("report_caught", Map.of("caught", List.of())));

		assertEquals(Map.of(), catching(llm));

		assertEquals(Prompts.WIDER_TESTS, ((SystemMessage) llm.questions().getFirst().getFirst()).text());
		String question = ((UserMessage) llm.questions().getFirst().getLast()).singleText();
		assertTrue(question.contains("1. sector.setName(request.name());   → removed call to Sector::setName"), question);
		assertTrue(question.contains("2. return DtoSector.from(sector);   → replaced return value with null"), question);
		assertTrue(question.contains("DtoSector save(Sector sector, DtoSectorIU request)"), question);
		assertFalse(question.contains("baskaMetot"), "Sadece bozulan metot verilmeli");
		for (String code : List.of("// SectorControllerTest#a", "piyasaKodu()", "ekranKodu()", "ajaninApiKodu()")) {
			assertTrue(question.contains(code), code);
		}
		assertFalse(question.contains("gizli"), question);
		assertTrue(question.indexOf("SectorControllerTest#a") < question.indexOf("MarketControllerTest#a"),
				"Sınıfın adını taşıyan test önce gelmeli, sınıra en son o takılır");
	}

	@Test
	@DisplayName("NFR-CI-09 LLM'in söylediği yetmez: test listede olmalı, denetim o testin kodunda aynen geçmeli")
	void acceptsOnlyProvenAnswers() {
		String test = "SectorControllerTest#a";
		String check = ".andExpect(jsonPath(\"$.data.name\").value(\"A\"))";
		assertEquals(Map.of(0, test), catching(answer(1, test, check)));
		assertEquals(Map.of(1, test), catching(answer(2, test, "send(sectorJson(\"A\")) .andExpect(jsonPath(\"$.data.name\")")),
				"Satır sonu ve boşluk farkı önemsizdir");
		assertEquals(Map.of(), catching(answer(1, "SectorControllerTest#uydurma", check)));
		assertEquals(Map.of(), catching(answer(1, "MarketControllerTest#a", check)), "Denetim başka testin");
		assertEquals(Map.of(), catching(answer(1, test, "jsonPath(\"$.data.name\").value(\"B\")")));
		assertEquals(Map.of(), catching(answer(1, test, "\"A\"")), "Kısa alıntı kanıt değildir");
		assertEquals(Map.of(), catching(answer(1, test, "")));
		assertEquals(Map.of(), catching(answer(0, test, check)));
		assertEquals(Map.of(), catching(answer(3, test, check)), "Listede olmayan bozma");
	}

	@Test
	@DisplayName("NFR-CI-07 / NFR-CI-09 cevapsız kalan soru \"yakalanmıyor\" sanılmaz, hata verir; model bırakılmaz")
	void reportsMissingAnswer() {
		assertThrows(RequestFailed.class, () -> catching(new ScriptedLlm().says("Hepsi yakalanıyor")));
		assertEquals(Map.of(), catching(new ScriptedLlm().calls(ScriptedLlm.call("report_caught", Map.of("caught", "hepsi")))));

		ScriptedLlm first = new ScriptedLlm().goesDown().says("ilk model");
		LlmGateway llm = ScriptedLlm.gateway(5, first, new ScriptedLlm().says("yedek"));
		assertThrows(RequestFailed.class, () -> widerTests(llm).catching(GAP));
		assertEquals("ilk model", llm.ask("kural", "soru").text());
	}

	@Test
	@DisplayName("NFR-CI-09 alanın integration testi yoksa LLM'e sorulmaz")
	void asksNothingWithoutWiderTests() {
		ScriptedLlm llm = new ScriptedLlm();
		assertEquals(Map.of(), widerTests(ScriptedLlm.gateway(5, llm))
				.catching(new CodeGap("com.muhammedsabri.service.impl.WatchlistServiceImpl", "list", GAP.mutants(), false)));
		assertEquals(0, llm.questions().size());
	}

	private Map<Integer, String> catching(ScriptedLlm llm) {
		return widerTests(ScriptedLlm.gateway(5, llm)).catching(GAP);
	}

	private WiderTests widerTests(LlmGateway llm) {
		return new WiderTests(project.resolve("src/main/java"), Requirements.read(project.resolve("docs/requirements.md")),
				TestCatalog.read(project.resolve("src/test/java")), llm);
	}

	private static ScriptedLlm answer(int mutation, String test, String check) {
		return new ScriptedLlm().calls(ScriptedLlm.call("report_caught",
				Map.of("caught", List.of(Map.of("mutation", mutation, "test", test, "check", check)))));
	}

	private void test(String file, String parent, String displayName, String body) throws IOException {
		write("src/test/java/com/muhammedsabri/" + file + ".java", "class %s%s { @Test @DisplayName(\"%s\") void a() { %s } }"
				.formatted(file.substring(file.lastIndexOf('/') + 1), parent, displayName, body));
	}

	private void write(String file, String content) throws IOException {
		Path path = project.resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}
}
