// P-13.6 – Eksik test analizinin testleri
package com.muhammedsabri.agent.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.analysis.MissingTests.Gap;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.ScriptedLlm;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.UserMessage;

class MissingTestsTest {

	private static final String REQUIREMENTS = """
			| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
			| FR-TRD-01 | Yetersiz bakiye reddedilir | `ORDER_CREATE` | 422 döner, **bakiye** değişmez. Emir `REJECTED` saklanır | — |
			| FR-TRD-02 | Alım bakiyeyi düşürür | `ORDER_CREATE` | Bakiye tutar + komisyon kadar azalır | — |
			| FR-LGE-01 | Lig açılır | `LEAGUE_CREATE` | 200, davet kodu üretilir | — |
			| NFR-API-09 | 500 dönmez | Integration, AI ajanı | Hiçbir istek 5xx almaz | — |
			| NFR-CI-01 | Aşamalar sırayla | Pipeline | Kırılınca durur | — |
			""";

	@TempDir
	private Path dir;
	private Path testsDir;

	@BeforeEach
	void writeFiles() throws IOException {
		testsDir = Files.createDirectory(dir.resolve("tests"));
		Files.writeString(dir.resolve("requirements.md"), REQUIREMENTS);
		Files.writeString(testsDir.resolve("OrderTest.java"), """
				class OrderTest {
					@Test @DisplayName("FR-TRD-01 yetersiz bakiye 422") void rejects() { expectStatus(422); }
					@Test @DisplayName("FR-LGE-01 lig açılır") void opens() { }
					@Test @DisplayName("FR-TRD-01 bakiye değişmez") void keepsCash() { }
					@Test @DisplayName("Cevap formatı") void format() { }
				}
				""");
	}

	@Test
	@DisplayName("NFR-TST-07 testi olmayan gereksinim ve numarasız test bulunur, pipeline'ın doğruladığı kural sayılmaz")
	void findsWithoutLlm() {
		MissingTests missing = find(new ScriptedLlm().goesDown(), ChangedCode.none("yok"));
		assertEquals(List.of("FR-TRD-02 Alım bakiyeyi düşürür", "NFR-API-09 500 dönmez"), missing.untested());
		assertEquals(List.of("OrderTest#format"), missing.unnumbered());
		assertEquals(List.of(), missing.gaps());
		assertTrue(missing.note().contains("404"), missing.note());
	}

	@Test
	@DisplayName("NFR-CI-08 LLM'in önerisi kriterdeki bir cümleye dayanmıyorsa elenir")
	void dropsInventedGaps() {
		ScriptedLlm llm = new ScriptedLlm().calls(gaps(
				gap("FR-TRD-01", "Emir REJECTED  saklanır.", "Reddedilen emrin kaydı denenmiyor"),
				gap("FR-TRD-01", "Kullanıcıya e-posta gider", "E-posta denenmiyor"),
				gap("FR-TRD-01", "422", "Çok kısa alıntı"),
				gap("FR-LGE-01", "bakiye değişmez", "Başka gereksinimin cümlesi"),
				gap("FR-TRD-02", "Bakiye tutar + komisyon kadar azalır", "Sorulmayan gereksinim"),
				gap("FR-LGE-01", "davet kodu üretilir", " "),
				Map.of("requirement", "FR-LGE-01", "quote", "davet kodu üretilir", "tested_by", "FR-LGE-01 davet kodu",
						"missing_case", "Denenmiş durum")));
		MissingTests missing = find(llm, ChangedCode.none("yok"));
		// Model açıklamayı yazmasa da öneri kaybolmaz.
		assertEquals(List.of(new Gap("FR-TRD-01", "Emir REJECTED  saklanır.", "Reddedilen emrin kaydı denenmiyor"),
				new Gap("FR-LGE-01", "davet kodu üretilir", "")), missing.gaps());
		assertEquals(null, missing.note());
	}

	@Test
	@DisplayName("NFR-CI-08 LLM'e kriter ve test kodu gider, en az testi olan önce, değişen kodun alanı hepsinden önce")
	void asksLeastTestedFirst() {
		String question = question(ChangedCode.none("yok"));
		assertTrue(question.contains("422 döner") && question.contains("expectStatus(422)"), question);
		assertTrue(question.contains("- FR-TRD-01 bakiye değişmez"), question);
		assertFalse(question.contains("FR-TRD-02") || question.contains("NFR-"), question);
		assertTrue(question.indexOf("FR-LGE-01") < question.indexOf("FR-TRD-01"), question);

		String changed = question(ChangedCode.of("diff --git a/x b/x\n+++ b/src/main/java/OrderServiceImpl.java\n+x\n"));
		assertTrue(changed.indexOf("FR-TRD-01") < changed.indexOf("FR-LGE-01"), changed);
	}

	@Test
	@DisplayName("NFR-CI-07 ana model cevap vermezse analiz yedeğe sorulmaz, yedeğin sınırı keşfe kalır")
	void doesNotAskBackup() {
		ScriptedLlm backup = new ScriptedLlm();
		MissingTests missing = MissingTests.find(Requirements.read(dir.resolve("requirements.md")), TestCatalog.read(testsDir),
				ChangedCode.none("yok"), ScriptedLlm.gateway(5, new ScriptedLlm().goesDown(), backup), 1);
		assertTrue(missing.note().startsWith("Model1 (model): 404"), missing.note());
		assertEquals(List.of(), backup.questions());
	}

	@Test
	@DisplayName("NFR-CI-07 model cevabı bozuk yazarsa Java'nın saydıkları kalır, neden yazar")
	void survivesBadAnswer() {
		MissingTests missing = find(new ScriptedLlm().breaksJson(), ChangedCode.none("yok"));
		assertEquals(2, missing.untested().size());
		assertTrue(missing.note().contains("tool_use_failed"), missing.note());
	}

	private String question(ChangedCode changes) {
		ScriptedLlm llm = new ScriptedLlm();
		find(llm, changes);
		assertEquals(1, llm.questions().size());
		return ((UserMessage) llm.questions().getFirst().getLast()).singleText();
	}

	private MissingTests find(ScriptedLlm llm, ChangedCode changes) {
		return MissingTests.find(Requirements.read(dir.resolve("requirements.md")), TestCatalog.read(testsDir), changes,
				ScriptedLlm.gateway(5, llm), 1);
	}

	@SafeVarargs
	private static ToolExecutionRequest gaps(Map<String, String>... gaps) {
		return ScriptedLlm.call("report_review", Map.of("parts", Arrays.asList(gaps)));
	}

	private static Map<String, String> gap(String requirement, String quote, String missing) {
		return Map.of("requirement", requirement, "quote", quote, "tested_by", "Yok", "missing_case", missing);
	}
}
