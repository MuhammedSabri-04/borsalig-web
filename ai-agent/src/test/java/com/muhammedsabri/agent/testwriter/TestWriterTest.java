// P-13.9 – Test yazarının testleri: sahte LLM ve hazır sınav sonuçlarıyla
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.report.WrittenTestsReport;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;

class TestWriterTest {

	private static final String CODE = "package com.muhammedsabri.ai;\nclass SectorServiceImplSaveTest { }";
	private static final Mutant MUTANT = new Mutant(7, "removed call to com/muhammedsabri/model/Sector::setName", false);
	private static final Mutant OTHER = new Mutant(8, "replaced return value with null", false);
	private static final CodeGap GAP = new CodeGap("com.muhammedsabri.service.impl.SectorServiceImpl", "save", List.of(MUTANT),
			false);
	private static final ExamResult PASSED = new ExamResult(Outcome.PASSED, "", List.of(MUTANT));

	@TempDir
	private Path project;

	private final List<String> examined = new ArrayList<>();

	@BeforeEach
	void writeProject() throws IOException {
		write("docs/requirements.md", """
				| FR-MKT-09 | Sektör eklenir | `MARKET_MANAGE` | Ad benzersizdir (409) | — |
				| FR-TRD-01 | Yetersiz bakiye | `ORDER_CREATE` | 422 | — |
				| NFR-API-09 | Aynı anda | — | 409 | — |
				| FR-WCH-01 | Listeye ekleme | `WATCHLIST_MANAGE` | 200 | — |
				""");
		write("src/main/java/com/muhammedsabri/service/impl/SectorServiceImpl.java", """
				// P-6.2 – Sektörler
				package com.muhammedsabri.service.impl;
				import java.util.List;
				import com.muhammedsabri.dto.DtoSectorIU;
				class SectorServiceImpl {
					void save(Sector sector, DtoSectorIU request) {
						sector.setName(request.name());
					}
				}
				""");
		write("src/main/java/com/muhammedsabri/dto/DtoSectorIU.java",
				"package com.muhammedsabri.dto;\npublic record DtoSectorIU(String name) {\n}\n");
		write("src/test/java/com/muhammedsabri/unit/service/UzunServiceImplTest.java", """
				import com.muhammedsabri.dto.DtoSectorIU;
				class UzunServiceImplTest { @InjectMocks Object benzerOrnek; String uzun = "%s"; }
				""".formatted("x".repeat(50)));
		write("src/test/java/com/muhammedsabri/unit/service/KisaServiceImplTest.java", "class KisaServiceImplTest { @InjectMocks Object kisaOrnek; }");
		write("src/test/java/com/muhammedsabri/unit/service/MocksuzServiceImplTest.java", "class MocksuzServiceImplTest { }");
		write("src/main/java/com/muhammedsabri/controller/impl/SectorControllerImpl.java", """
				package com.muhammedsabri.controller.impl;
				import com.muhammedsabri.dto.DtoSectorIU;
				import com.muhammedsabri.service.ISectorService;
				@RequestMapping("/api/v1/sectors") class SectorControllerImpl { }
				""");
		write("src/main/java/com/muhammedsabri/service/ISectorService.java", "public interface ISectorService { }");
		write("src/main/java/com/muhammedsabri/controller/impl/OrderControllerImpl.java", "class OrderControllerImpl { }");
		for (String base : List.of("AuthIntegrationTest", "TestData")) {
			write("src/test/java/com/muhammedsabri/support/" + base + ".java", "public class " + base + " { }");
		}
		write("src/test/java/com/muhammedsabri/support/TradingIntegrationTest.java", """
				public abstract class TradingIntegrationTest {
					@Autowired protected MockMvc mockMvc;
					// Yeni bir yatırımcı.
					protected Investor investor(String cash) { gizliGovde(); }
					private void gizliYardimci() { }
				}
				""");
		write("src/test/java/com/muhammedsabri/integration/ShortTest.java", "class ShortTest extends AuthIntegrationTest { @Test void a() { } }");
	}

	private void writeSectorApiTest() throws IOException {
		write("src/test/java/com/muhammedsabri/integration/SectorControllerTest.java", """
				class SectorControllerTest extends TradingIntegrationTest {
					@Test @DisplayName("FR-MKT-09 sektör eklenir") void adds() { mevcutTestinKodu(); }
				}
				""");
	}

	@Test
	@DisplayName("NFR-CI-09 kural boşluğunda LLM mevcut testleri, adresleri ve temel sınıfın yardımcılarını görür")
	void givesApiContext() throws Exception {
		writeSectorApiTest();
		ScriptedLlm llm = new ScriptedLlm()
				.calls(ScriptedLlm.call("write_test", Map.of("code", CODE.replace("SectorServiceImplSaveTest", "FrMkt09ApiTest"))));
		// Metindeki satır sonu ve ters bölü, yorumun arkasına kod ekletemez.
		RuleGap gap = new RuleGap("FR-MKT-09", "Ad benzersizdir (409)", "Aynı ad\nclass X { } \\u000a denenmiyor");

		WrittenTest test = write(gap, llm, new ExamResult(Outcome.PASSED, "3 kez geçti", List.of()));

		assertTrue(test.isPassed(), test.note());
		assertEquals("FrMkt09ApiTest", test.className());
		assertEquals("// P-13.9 – AI ajanı yazdı: FR-MKT-09: Aynı ad class X { } u000a denenmiyor", test.code().lines().findFirst().orElseThrow());
		assertEquals(Prompts.API_TEST_WRITER, rules(llm));
		String question = question(llm, 0);
		assertTrue(question.contains("Ad benzersizdir (409)\nAynı ad"), "Kriterdeki cümle ve eksik parça birlikte verilmeli");
		assertTrue(question.contains("Kabul kriteri: Ad benzersizdir (409)"), question);
		assertTrue(question.contains("- SectorControllerTest#adds: FR-MKT-09 sektör eklenir"), question);
		assertTrue(question.contains("mevcutTestinKodu()"), question);
		assertTrue(question.contains("/api/v1/sectors"), question);
		assertFalse(question.contains("OrderControllerImpl"), "Başka alanın adresleri verildi");
		assertTrue(question.contains("record DtoSectorIU(String name)"), question);
		assertFalse(question.contains("interface ISectorService"), "Controller'ın sadece DTO'ları verilmeli");
		assertTrue(question.contains("protected Investor investor(String cash);"), question);
		assertFalse(question.contains("gizli"), "Gövde ya da private metot verildi");
		assertTrue(question.contains("örnek test: SectorControllerTest.java"), question);
	}

	@Test
	@DisplayName("NFR-CI-09 örnek API testi: gereksinimi en çok deneyen, yoksa aynı alandan, o da yoksa en kısası")
	void choosesApiExample() throws Exception {
		writeSectorApiTest();
		assertEquals("SectorControllerTest.java", apiExample("FR-MKT-09"));
		// Hiç denenmeyen gereksinim: aynı alanın testi, daha kısa olan ShortTest'ten önce gelir.
		write("src/test/java/com/muhammedsabri/integration/OrderControllerTest.java",
				"class OrderControllerTest extends TradingIntegrationTest { @Test @DisplayName(\"FR-TRD-02 uzun\") void a() { } }");
		assertEquals("OrderControllerTest.java", apiExample("FR-TRD-01"));
		assertEquals("ShortTest.java", apiExample("FR-WCH-01"));
	}

	private String apiExample(String requirement) {
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("skip_gap", Map.of("reason", "x")));
		write(new RuleGap(requirement, "alıntı", ""), llm);
		return question(llm, 0).replaceFirst("(?s).*örnek test: (\\w+\\.java).*", "$1");
	}

	@Test
	@DisplayName("NFR-CI-09 kural boşlukları: önce hiç testi olmayan, sonra LLM'in önerdiği; sadece FR ve her gereksinim bir kez")
	void readsRuleGaps() {
		MissingTests missing = new MissingTests(List.of("FR-MKT-09 Sektör eklenir", "NFR-API-09 Aynı anda"), List.of(),
				List.of(new MissingTests.Gap("FR-MKT-09", "yinelenen", "x"), new MissingTests.Gap("FR-TRD-01", "422", "Sınır değeri")), null);
		List<RuleGap> gaps = RuleGap.from(missing, Requirements.read(project.resolve("docs/requirements.md")));
		assertEquals(List.of("FR-MKT-09: \"Ad benzersizdir (409)\" – Bu gereksinimin hiç testi yok", "FR-TRD-01: \"422\" – Sınır değeri"),
				gaps.stream().map(RuleGap::toString).toList());
		assertEquals("FR-TRD-01: \"422\"", new RuleGap("FR-TRD-01", "422", "").toString());
	}

	@Test
	@DisplayName("NFR-CI-09 sınavı geçen test, kapattığı boşluğu söyleyen ilk satırla döner")
	void returnsPassingTest() {
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));

		WrittenTest test = write(llm, PASSED);

		assertTrue(test.isPassed());
		assertEquals("SectorServiceImplSaveTest", test.className());
		assertEquals("// P-13.9 – AI ajanı yazdı: SectorServiceImpl#save içinde fark edilmeyen 1 bozmayı yakalar\n" + CODE, test.code());
		assertEquals(List.of(PASSED), test.attempts());
		assertNull(test.note());
		assertEquals(List.of(CODE), examined);
	}

	@Test
	@DisplayName("NFR-CI-09 LLM bozulan satırı, sınıfı, kullandığı tipleri, alanının gereksinimlerini ve örnek testi görür")
	void givesContext() {
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		write(llm, PASSED);
		assertEquals(Prompts.TEST_WRITER, rules(llm));
		String question = question(llm, 0);
		assertTrue(question.contains("ad SectorServiceImplSaveTest"), question);
		assertTrue(question.contains("- sector.setName(request.name());   → removed call to Sector::setName"), question);
		assertTrue(question.contains("class SectorServiceImpl {"), question);
		assertTrue(question.contains("record DtoSectorIU(String name)"), question);
		assertTrue(question.contains("FR-MKT-09 Sektör eklenir: Ad benzersizdir (409)"), question);
		assertFalse(question.contains("FR-TRD-01"), "Başka alanın gereksinimi verildi");
		assertTrue(question.contains("benzerOrnek"), "Sınıfın testi yokken aynı sınıfları kullanan test örnek olmalı");
		assertFalse(question.contains("kisaOrnek"), question);
		assertFalse(question.contains("import java.util.List"), "Sınıfın import'ları verilmemeli");
	}

	@Test
	@DisplayName("NFR-CI-09 bozmaların hepsini integration testi yakalıyorsa test yazılmaz, nedeni o testin adıdır")
	void skipsGapCaughtByWiderTest() throws Exception {
		writeSectorApiTest();
		ScriptedLlm llm = new ScriptedLlm().calls(caught(1), caught(2));
		WrittenTest test = write(new CodeGap(GAP.className(), "save", List.of(MUTANT, OTHER), false), llm);
		assertTrue(test.isSkipped());
		assertEquals("Zaten deneniyor: SectorControllerTest#adds", test.note());
		assertEquals(2, ((CodeGap) test.gap()).mutants().size(), "Raporda boşluğun tamamı görünmeli");
		assertEquals(1, llm.questions().size(), "Test istenmemeli");
	}

	@Test
	@DisplayName("NFR-CI-09 bozmaların bir kısmı yakalanıyorsa test sadece kalanlar için istenir ve sınanır")
	void writesOnlyForWhatIsLeft() throws Exception {
		writeSectorApiTest();
		ScriptedLlm llm = new ScriptedLlm().calls(caught(1)).calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		WrittenTest test = write(new CodeGap(GAP.className(), "save", List.of(MUTANT, OTHER), true), llm, PASSED);
		assertTrue(test.isPassed());
		assertEquals(new CodeGap(GAP.className(), "save", List.of(OTHER), true), test.gap());
		assertFalse(question(llm, 1).contains("Sector::setName"), question(llm, 1));
		assertTrue(question(llm, 1).contains("replaced return value with null"), question(llm, 1));
	}

	@Test
	@DisplayName("NFR-CI-09 integration testleriyle karşılaştırılamazsa test yine yazılır, bu yanında söylenir")
	void writesWithWarningWhenComparisonFails() throws Exception {
		writeSectorApiTest();
		WrittenTest test = write(new ScriptedLlm().says("bilmem").calls(ScriptedLlm.call("write_test", Map.of("code", CODE))), PASSED);
		assertTrue(test.isPassed());
		assertEquals(GAP, test.gap());
		assertEquals("integration testleriyle karşılaştırılamadı: LLM sonucu araçla bildirmedi", test.note());
		String report = WrittenTestsReport.markdown(List.of(test), ScriptedLlm.gateway(1, new ScriptedLlm()));
		assertTrue(report.contains("fark edilmeyen 1 bozmayı yakalar, integration testleriyle karşılaştırılamadı: LLM"), report);
	}

	private static ToolExecutionRequest caught(int mutation) {
		return ScriptedLlm.call("report_caught", Map.of("caught", List.of(
				Map.of("mutation", mutation, "test", "SectorControllerTest#adds", "check", "mevcutTestinKodu()"))));
	}

	@Test
	@DisplayName("NFR-CI-09 sınıfın kendi testi varsa örnek odur")
	void prefersOwnTestAsExample() throws Exception {
		write("src/test/java/com/muhammedsabri/unit/service/SectorServiceImplTest.java", "class SectorServiceImplTest { @InjectMocks Object a; } // kendi testi " + "x".repeat(99));
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		write(llm, PASSED);
		assertTrue(question(llm, 0).contains("kendi testi"));
		assertFalse(question(llm, 0).contains("benzerOrnek"));
	}

	@Test
	@DisplayName("NFR-CI-09 elenen testin nedeni ve kodu LLM'e geri verilir, düzelttiği test geçebilir")
	void retriesWithReason() {
		String fixed = CODE + "\n// düzeltildi";
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)))
				.calls(ScriptedLlm.call("write_test", Map.of("code", fixed)));

		WrittenTest test = write(llm, ExamResult.of(Outcome.NOT_COMPILED, "cannot find symbol getName()"), PASSED);

		assertTrue(test.isPassed());
		assertEquals(2, test.attempts().size());
		assertFalse(question(llm, 0).contains("Önceki denemen"));
		assertTrue(question(llm, 1).contains("cannot find symbol getName()"));
		assertTrue(question(llm, 1).contains(CODE));
		assertTrue(question(llm, 1).contains("class SectorServiceImpl {"), "İkinci soru da bütün bilgiyi taşımalı");
		assertEquals(List.of(), test.suspicions());
	}

	@Test
	@DisplayName("NFR-CI-09 üç denemede geçemeyen test verilmez, dördüncü kez sorulmaz")
	void stopsAfterThreeAttempts() {
		ScriptedLlm llm = new ScriptedLlm();
		for (int i = 0; i < 4; i++) {
			llm.calls(ScriptedLlm.call("write_test", Map.of("code", CODE + "\n// " + i)));
		}
		ExamResult useless = ExamResult.of(Outcome.USELESS, "bozulunca da geçti");
		WrittenTest test = write(llm, useless, useless, useless, PASSED);
		assertFalse(test.isPassed());
		assertEquals("3 denemede sınavı geçen test yazılamadı", test.note());
		assertEquals(3, llm.questions().size());
	}

	@Test
	@DisplayName("NFR-CI-09 sağlam kodda tutmayan beklenti, sonraki deneme geçse de şüphe olarak kalır")
	void keepsSuspicion() {
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)))
				.calls(ScriptedLlm.call("write_test", Map.of("code", CODE + "\n// 2")))
				.calls(ScriptedLlm.call("write_test", Map.of("code", CODE + "\n// 3")));
		String wrong = "saves: org.opentest4j.AssertionFailedError expected: 1 but was: 2";

		WrittenTest test = write(llm, ExamResult.of(Outcome.FAILED, wrong),
				ExamResult.of(Outcome.FAILED, "saves: java.lang.NullPointerException"), PASSED);

		assertTrue(test.isPassed());
		assertEquals(List.of(wrong), test.suspicions());
		assertTrue(question(llm, 1).contains("Testi kodun bugünkü sonucuna uydurma"));
	}

	@Test
	@DisplayName("NFR-CI-09 aynı sayının farklı yazımı şüphe sayılmaz, farklı sayı sayılır")
	void ignoresSameNumber() {
		String first = "Test bozulmamış kodda kırıldı.\n";
		String same = "a: java.lang.AssertionError JSON path \"$.data.commission\" expected:<2.00> but was:<2.0>";
		assertFalse(ExamResult.of(Outcome.FAILED, first + same).isSuspicion());
		assertFalse(ExamResult.of(Outcome.FAILED, first + "a: AssertionFailedError expected: 2.00 but was: 2.0").isSuspicion());
		assertTrue(ExamResult.of(Outcome.FAILED, first + same.replace("<2.0>", "<2.05>")).isSuspicion());
		assertTrue(ExamResult.of(Outcome.FAILED, first + same + "\nb: java.lang.AssertionError Status expected:<200> but was:<409>")
				.isSuspicion(), "Yanındaki gerçek şüphe kaybolmamalı");
	}

	@Test
	@DisplayName("NFR-CI-09 aynı kod yeniden gönderilirse sınav tekrarlanmaz")
	void stopsWhenCodeIsRepeated() {
		ScriptedLlm llm = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)))
				.calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		WrittenTest test = write(llm, ExamResult.of(Outcome.FAILED, "AssertionFailedError"), PASSED);
		assertFalse(test.isPassed());
		assertEquals("LLM elenen testi değiştirmeden yeniden gönderdi", test.note());
		assertEquals(1, examined.size());
		assertEquals(1, test.suspicions().size());
	}

	@Test
	@DisplayName("NFR-CI-09 LLM'in önemsiz bulduğu boşluğa test yazılmaz, gerekçesi saklanır")
	void keepsReasonOfSkippedGap() {
		WrittenTest test = write(new ScriptedLlm().calls(ScriptedLlm.call("skip_gap", Map.of("reason", "Sadece log yazıyor"))));
		assertFalse(test.isPassed());
		assertTrue(test.isSkipped());
		assertEquals("Sadece log yazıyor", test.note());
		assertEquals(List.of(), examined);
	}

	@Test
	@DisplayName("NFR-CI-07 LLM'e ulaşılamazsa test yazılmaz, ajan çökmez; yedek model aynı soruyu alır")
	void survivesOutage() {
		WrittenTest none = write(new ScriptedLlm().goesDown());
		assertFalse(none.isPassed());
		assertTrue(none.note().startsWith("LLM'e sorulamadı: "), none.note());

		ScriptedLlm backup = new ScriptedLlm().calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		assertTrue(writer(List.of(PASSED), new ScriptedLlm().goesDown(), backup).write(GAP).isPassed());
		assertTrue(question(backup, 0).contains("class SectorServiceImpl {"));
	}

	@Test
	@DisplayName("NFR-CI-09 araç çağırmayan cevap ve yanlış sınıf adı sınava girmeden elenir")
	void rejectsAnswerWithoutCode() {
		ScriptedLlm llm = new ScriptedLlm().says("İşte test").calls(
				ScriptedLlm.call("write_test", Map.of("code", "class BaskaTest { }"))).calls(ScriptedLlm.call("write_test", Map.of("code", CODE)));
		WrittenTest test = write(llm, PASSED);
		assertEquals(List.of("write_test aracıyla kod gönderilmedi", "Sınıfın adı SectorServiceImplSaveTest olmalı", ""),
				test.attempts().stream().map(ExamResult::message).toList());
		assertEquals(1, examined.size());
	}

	@Test
	@DisplayName("NFR-CI-09 yedek modelin araç yerine metne yazdığı kod da sınava girer")
	void readsCodeFromText() {
		WrittenTest test = write(new ScriptedLlm().says("**Test**\n\n```java\n" + CODE + "\n```\nAçıklama"), PASSED);
		assertTrue(test.isPassed(), test.note());
		assertEquals(List.of(CODE), examined);
	}

	@Test
	@DisplayName("NFR-CI-09 aynı metot için daha önce eklenen testin adı kullanılmaz")
	void choosesFreeName() throws Exception {
		write("src/test/java/com/muhammedsabri/ai/SectorServiceImplSaveTest.java", "class SectorServiceImplSaveTest { }");
		write("src/test/java/com/muhammedsabri/ai/SectorServiceImplSave2Test.java", "class SectorServiceImplSave2Test { }");
		assertEquals("SectorServiceImplSave3Test", write(new ScriptedLlm()).className());
	}

	private WrittenTest write(ScriptedLlm llm, ExamResult... results) {
		return write(GAP, llm, results);
	}

	private WrittenTest write(Gap gap, ScriptedLlm llm, ExamResult... results) {
		return writer(Arrays.asList(results), llm).write(gap);
	}

	private TestWriter writer(List<ExamResult> results, ScriptedLlm... models) {
		Deque<ExamResult> left = new ArrayDeque<>(results);
		return new TestWriter(project, Requirements.read(project.resolve("docs/requirements.md")),
				TestCatalog.read(project.resolve("src/test/java")), ScriptedLlm.gateway(20, models),
				(code, gap) -> {
					examined.add(code);
					return left.remove();
				});
	}

	private static String rules(ScriptedLlm llm) {
		return ((SystemMessage) llm.questions().getFirst().getFirst()).text();
	}

	private static String question(ScriptedLlm llm, int index) {
		return ((UserMessage) llm.questions().get(index).getLast()).singleText();
	}

	private void write(String file, String content) throws IOException {
		Path path = project.resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}
}
