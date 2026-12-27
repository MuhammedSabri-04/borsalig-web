// P-13.6, P-13.7 – Log satırlarını seçmenin ve olası nedeni sormanın testleri
package com.muhammedsabri.agent.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.analysis.LogAnalyst.Case;
import com.muhammedsabri.agent.analysis.LogAnalyst.Diagnosis;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.referee.Finding;

import dev.langchain4j.data.message.UserMessage;

class LogAnalystTest {

	// GitHub makinesinde saat dilimi UTC'dir ve zaman Z ile biter, yerelde +03:00 ile.
	private static final String LOG = """
			2026-12-27T14:00:01.000+03:00  INFO 1 --- [main] c.m.starter : Started
			2026-12-27T11:00:08.010Z  WARN 1 --- [exec-1] c.m.handler : sağlam adım
			2026-12-27T14:00:09.900+03:00 ERROR 1 --- [exec-1] c.m.handler : önceki adım
			2026-12-27T14:00:10.050+03:00 ERROR 1 --- [exec-2] c.m.handler : Beklenmeyen hata eyJhbGci.eyJzdWIi.imza cok-gizli

			java.lang.NullPointerException: price is null
				at com.muhammedsabri.service.impl.OrderServiceImpl.buy(OrderServiceImpl.java:88)
				at org.springframework.aop.Framework.invoke(Framework.java:1)
				... 52 common frames omitted
			2026-12-27T14:00:10.600+03:00 ERROR 1 --- [exec-3] c.m.handler : tekrar denemesi
			""";
	private static final Step EARLIER = step(1, "GET", "/api/v1/orders", 200, "2026-12-27T11:00:08Z");
	private static final Step BROKEN = step(2, "POST", "/api/v1/orders", 500, "2026-12-27T11:00:10.0009Z");
	private static final String DIFF = """
			diff --git a/a b/a
			+++ b/src/main/java/LeagueServiceImpl.java
			+lig satırı
			diff --git a/b b/b
			+++ b/src/main/java/OrderServiceImpl.java
			+emir satırı
			""";

	@TempDir
	private Path dir;

	@Test
	@DisplayName("NFR-CI-08 / NFR-SEC-02 sadece hatalı adımın log satırları alınır, çerçeve satırları atılır, sır maskelenir")
	void readsLinesOfBrokenStep() throws Exception {
		Diagnosis diagnosis = explain(new ScriptedLlm().goesDown(), log(), BROKEN.toString());
		assertEquals(List.of(
				"2026-12-27T14:00:10.050+03:00 ERROR 1 --- [exec-2] c.m.handler : Beklenmeyen hata *** ***",
				"java.lang.NullPointerException: price is null",
				"\tat com.muhammedsabri.service.impl.OrderServiceImpl.buy(OrderServiceImpl.java:88)"), diagnosis.log());
		assertEquals("", diagnosis.cause());
		assertTrue(diagnosis.note().contains("404"), diagnosis.note());
	}

	@Test
	@DisplayName("NFR-CI-08 bulgu sonraki bir istekten sonra görülse de 5xx dönen isteğin logu alınır")
	void readsLinesOfServerError() throws Exception {
		assertEquals(3, explain(new ScriptedLlm(), log(), "3. ali GET /api/v1/portfolios → 200").log().size());
	}

	@Test
	@DisplayName("NFR-CI-08 cevabı 200 olan istekten sonra hesap bozulduysa o isteğin logu da alınır")
	void readsLinesOfWrongResult() throws Exception {
		List<String> lines = explain(new ScriptedLlm(), log(), EARLIER.toString()).log();
		assertEquals(4, lines.size());
		assertTrue(lines.getFirst().endsWith("sağlam adım"), lines.toString());
	}

	@Test
	@DisplayName("NFR-CI-08 LLM'e bulgu, adımlar, log ve önce ilgili dosyanın değişikliği gider, cevabı tek satır olur")
	void asksCause() throws Exception {
		ScriptedLlm llm = new ScriptedLlm().says("Fiyat boş.\n::error::Emir servisi");
		Diagnosis diagnosis = explain(llm, log(), BROKEN.toString());
		assertEquals("Fiyat boş. ::error::Emir servisi", diagnosis.cause());
		assertEquals(null, diagnosis.note());
		String question = question(llm);
		assertTrue(question.contains("[RED] NFR-API-09 – beklenen: 5xx yok, görülen: 500 {\"hostName\":\"***\"}"), question);
		assertTrue(question.contains("2. ali POST /api/v1/orders → 500 gövde: {\"quantity\":1} cevap: {}"), question);
		assertTrue(question.contains("price is null"), question);
		assertFalse(question.contains("cok-gizli") || question.contains("eyJ"), question);
		assertTrue(question.indexOf("emir satırı") < question.indexOf("lig satırı"), question);
	}

	@Test
	@DisplayName("NFR-CI-08 log yoksa, okunamıyorsa ya da LLM boş cevap verirse ajan durmaz, neyin eksik olduğu yazar")
	void survivesMissingInput() throws Exception {
		ScriptedLlm llm = new ScriptedLlm().says(" ");
		assertEquals(new Diagnosis("", "LLM boş cevap verdi", List.of()), explain(llm, null, BROKEN.toString()));
		assertTrue(question(llm).contains("Log dosyası verilmedi"));
		Path missing = dir.resolve("yok.log");
		assertEquals(List.of("Log okunamadı: " + missing), explain(new ScriptedLlm(), missing, BROKEN.toString()).log());
		ScriptedLlm quiet = new ScriptedLlm();
		Step silent = step(1, "GET", "/api/v1/orders", 200, "2026-12-27T11:00:05Z");
		assertEquals(List.of(), new LogAnalyst(log(), ChangedCode.none("yok"), new Mask(Map.of()))
				.explain(List.of(new Case("Alım", List.of(), List.of(red(silent.toString())), List.of(silent))),
						ScriptedLlm.gateway(1, quiet)).log());
		assertTrue(question(quiet).contains("Uygulama bu adımlarda loga hiçbir şey yazmadı"), question(quiet));
	}

	private Diagnosis explain(ScriptedLlm llm, Path log, String after) {
		Case broken = new Case("Alım", List.of("INV-01", "FR-TRD-02"), List.of(red(after)), List.of(EARLIER, BROKEN));
		return new LogAnalyst(log, ChangedCode.of(DIFF), new Mask(Map.of("DB_PASSWORD", "cok-gizli")))
				.explain(List.of(broken), ScriptedLlm.gateway(1, llm));
	}

	private Path log() throws Exception {
		return Files.writeString(dir.resolve("app.log"), LOG);
	}

	private static Finding red(String after) {
		return Finding.red("NFR-API-09", "5xx yok", "500 {\"hostName\":\"Alinin-Bilgisayari\"}", after);
	}

	private static String question(ScriptedLlm llm) {
		return ((UserMessage) llm.questions().getFirst().getLast()).singleText();
	}

	private static Step step(int no, String method, String path, int status, String at) {
		String body = method.equals("POST") ? "{\"quantity\":1}" : null;
		return new Step(no, "ali", method, path, body, status, "{}", at, 40, null, null, new Request("ali", method, path, body));
	}
}
