// P-13.9 – write-tests komutunun testleri: sahte LLM ve Maven'ın yerine hazır raporlar
package com.muhammedsabri.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.testwriter.Build.Result;

import dev.langchain4j.agent.tool.ToolExecutionRequest;

class WriteTestsTest {

	@TempDir
	private Path project;

	private final ByteArrayOutputStream output = new ByteArrayOutputStream();

	// Dört sınıfta birer kod boşluğu ve hiç testi olmayan bir gereksinim (FR-MKT-02).
	@BeforeEach
	void writeProject() throws IOException {
		write("docs/requirements.md", """
				| FR-MKT-02 | Sektörler listelenir | — | 200 döner | — |
				| FR-MKT-09 | Sektör eklenir | `MARKET_MANAGE` | Ad benzersizdir (409) | — |
				""");
		StringBuilder mutations = new StringBuilder();
		for (String name : List.of("A", "B", "C", "D")) {
			write("src/main/java/com/x/" + name + ".java", "class " + name + " {\n\tvoid save() {\n\t\tdone();\n\t}\n}\n");
			mutations.append(mutation("NO_COVERAGE", name));
		}
		write("target/pit-reports/mutations.xml", "<mutations>" + mutations + "</mutations>");
		write("src/main/java/com/muhammedsabri/controller/impl/SectorControllerImpl.java", "class SectorControllerImpl { }");
		write("src/test/java/com/muhammedsabri/unit/service/AServiceImplTest.java", "class AServiceImplTest { @InjectMocks Object a; }");
		for (String base : List.of("TradingIntegrationTest", "AuthIntegrationTest", "TestData")) {
			write("src/test/java/com/muhammedsabri/support/" + base + ".java", "public class " + base + " { }");
		}
		write("src/test/java/com/muhammedsabri/integration/SectorControllerTest.java",
				"class SectorControllerTest extends TradingIntegrationTest { @Test @DisplayName(\"FR-MKT-09 a\") void a() { } }");
	}

	@Test
	@DisplayName("NFR-CI-09 önce kural, sonra kod boşlukları denenir, geçen testler ve rapor klasöre yazılır, proje değişmez")
	void writesPassingTests() throws Exception {
		ScriptedLlm llm = new ScriptedLlm().says("eksik test önerisi yok").calls(api("FrMkt02ApiTest", "status().isOk()")).calls(unit("ASaveTest"))
				.calls(ScriptedLlm.call("skip_gap", Map.of("reason", "Sadece @Slf4j ile log yazıyor"))).calls(unit("CSaveTest"));

		run(llm, "--summary=" + project.resolve("ozet.md"));

		Path tests = project.resolve("target/ai-tests/src/test/java/com/muhammedsabri/ai");
		assertTrue(Files.readString(tests.resolve("ASaveTest.java"))
				.startsWith("// P-13.9 – AI ajanı yazdı: A#save içinde fark edilmeyen 1 bozmayı yakalar\npackage com.muhammedsabri.ai;"));
		assertTrue(Files.readString(tests.resolve("FrMkt02ApiTest.java"))
				.startsWith("// P-13.9 – AI ajanı yazdı: FR-MKT-02: Bu gereksinimin hiç testi yok\n"));
		// Önemsiz bulunan boşluk hak yemez, üçüncü test yine yazılır.
		assertTrue(Files.exists(tests.resolve("CSaveTest.java")), this::printed);
		assertTrue(printed().contains("Boşluklar: 4 sınıfta fark edilmeyen bozma, 1 gereksinimde denenmeyen durum" + System.lineSeparator()), printed());
		assertTrue(printed().contains("  PASSED: 3 kez geçti, 1 bozmanın 1 tanesini yakaladı"), printed());
		assertTrue(printed().contains("  Gerek görülmedi: Sadece @Slf4j"), printed());
		assertTrue(printed().indexOf("Deneniyor: FR-MKT-02") < printed().indexOf("Deneniyor: A#save"), printed());
		assertFalse(printed().contains("::warning"), "Şüphe yokken uyarı çıkmamalı");
		assertFalse(printed().contains("D#save"), "Bir çalışmada en fazla 3 test yazılır");
		String report = Files.readString(project.resolve("target/ai-tests/report.md"));
		assertTrue(report.contains("| ASaveTest | Unit | A#save içinde fark edilmeyen 1 bozmayı yakalar | 3 kez geçti, 1 bozmanın 1 tanesini yakaladı |"), report);
		assertTrue(report.contains("| FrMkt02ApiTest | API | FR-MKT-02: "), report);
		assertTrue(report.contains("API testinin boşluğunu LLM önerdi."), report);
		assertFalse(report.contains("Şüpheler"), report);
		assertTrue(report.contains("### Kullanılan modeller"), report);
		assertTrue(report.contains("### LLM'in gerek görmedikleri"), report);
		assertTrue(report.contains("Sadece @\u200BSlf4j ile log yazıyor"), "PR'da kullanıcıya bildirim gönderirdi: " + report);
		assertEquals(report, Files.readString(project.resolve("ozet.md")));
		assertFalse(Files.exists(project.resolve("src/test/java/com/muhammedsabri/ai/ASaveTest.java")));
	}

	@Test
	@DisplayName("NFR-CI-09 sağlam kodda tutmayan beklenti raporda şüphe, GitHub'da uyarı olur; test verilmez")
	void reportsSuspicion() throws Exception {
		ScriptedLlm llm = new ScriptedLlm().says("yok").calls(ScriptedLlm.call("skip_gap", Map.of("reason", "deneniyor")))
				.calls(unit("ASaveTest")).calls(unit("ASaveTest"));
		healthy = "<testcase name='a'><failure type='org.opentest4j.AssertionFailedError' message='%100 beklenen 409, gelen 200'/></testcase>";
		run(llm);
		String report = Files.readString(project.resolve("target/ai-tests/report.md"));
		assertTrue(report.contains("Bu çalışmada sınavı geçen test yok."), report);
		assertTrue(report.contains("### 🟡 Şüpheler"), report);
		assertTrue(report.contains("| a: org.opentest4j.AssertionFailedError %100 beklenen 409, gelen 200 |"), report);
		List<String> warnings = printed().lines().filter(line -> line.startsWith("::warning")).toList();
		assertEquals(1, warnings.size(), printed());
		assertTrue(warnings.getFirst().startsWith("::warning title=Test yazarı şüphesi::A#save"), warnings.toString());
		assertTrue(warnings.getFirst().endsWith("AssertionFailedError %25100 beklenen 409, gelen 200"), warnings.toString());
		assertFalse(report.contains("API testinin boşluğunu"), report);
		assertFalse(Files.exists(project.resolve("target/ai-tests/src")));
	}

	@Test
	@DisplayName("NFR-CI-07 LLM'e ulaşılamazsa komut hata vermeden biter, nedeni rapora yazılır")
	void survivesOutage() throws Exception {
		run(new ScriptedLlm().goesDown().goesDown());
		assertTrue(Files.readString(project.resolve("target/ai-tests/report.md")).contains("LLM'e sorulamadı"));
	}

	@Test
	@DisplayName("NFR-CI-09 çıktı klasörü doluysa ajan durur, eski test PR'a karışmaz")
	void stopsWhenOutputIsNotEmpty() throws Exception {
		write("target/ai-tests/eski.txt", "eski");
		AgentException e = assertThrows(AgentException.class, () -> run(new ScriptedLlm()));
		assertTrue(e.getMessage().startsWith("Çıktı klasörü boş değil"), e.getMessage());
	}

	@Test
	@DisplayName("NFR-CI-06 write-tests yanlış parametrede ve rapor yokken 2 koduyla çıkar")
	void rejectsWrongOptions() {
		assertEquals(2, new AgentMain(Map.of(), new PrintStream(output, true, StandardCharsets.UTF_8), List.of(), List::of)
				.run(new String[] { "write-tests", "--target=http://localhost:1" }));
		assertTrue(printed().contains("Bilinmeyen parametre: --target"), printed());
		assertEquals(2, new AgentMain(Map.of(), new PrintStream(output, true, StandardCharsets.UTF_8), List.of(), List::of)
				.run(new String[] { "write-tests", "--project=" + project, "--mutations=" + project.resolve("yok.xml") }));
	}

	@Test
	@DisplayName("NFR-CI-09 write-tests parametreleri verilmezse varsayılanını alır")
	void readsDefaults() {
		assertEquals(new WriteTestsOptions(Path.of("."), Path.of("./target/pit-reports/mutations.xml"), Path.of("./target/ai-tests"),
				null, null, 1_200, 20), WriteTestsOptions.parse(new String[0]));
	}

	// Bozulmamış kodda çalışan testin raporu.
	private String healthy = "<testcase name='a'/>";

	private void run(ScriptedLlm llm, String... args) {
		String[] all = Stream.concat(Stream.of("--project=" + project), Stream.of(args)).toArray(String[]::new);
		new WriteTests(WriteTestsOptions.parse(all), List.of(ScriptedLlm.provider("Model", llm, null)), this::build,
				new Mask(Map.of()), new PrintStream(output, true, StandardCharsets.UTF_8)).run();
	}

	private Result build(Duration limit, String... args) {
		try {
			if (args[0].equals("-Pmutasyon")) {
				String name = args[2].replaceAll(".*\\.(\\w+)\\*", "$1");
				write("target/sinav/mutations.xml", "<mutations>" + mutation("KILLED", name) + "</mutations>");
				return new Result(0, "", true);
			}
			String test = args[1].substring("-Dtest=".length());
			String code = Files.readString(project.resolve("src/test/java/com/muhammedsabri/ai/" + test + ".java"));
			String cases = code.contains("aYanlis1") ? "<testcase name='aTekrar2'/><testcase name='aTekrar3'/><testcase name='aYanlis1'><failure/></testcase>" : healthy;
			write("target/surefire-reports/TEST-com.muhammedsabri.ai." + test + ".xml",
					"<testsuite tests='1' skipped='0'>" + cases + "</testsuite>");
			return new Result(cases.contains("<failure") ? 1 : 0, "", true);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static ToolExecutionRequest unit(String name) {
		return ScriptedLlm.call("write_test", Map.of("code", "package com.muhammedsabri.ai;\nclass " + name
				+ " { @Test @DisplayName(\"FR-MKT-09 a\") void a() { } }"));
	}

	private static ToolExecutionRequest api(String name, String check) {
		return ScriptedLlm.call("write_test", Map.of("code", """
				package com.muhammedsabri.ai;
				import com.muhammedsabri.support.TradingIntegrationTest;
				class %s extends TradingIntegrationTest {
					@Test @DisplayName("FR-MKT-02 a") void a() { mockMvc.perform(x()).andExpect(%s); }
				}
				""".formatted(name, check)));
	}

	private static String mutation(String status, String name) {
		return "<mutation status='" + status + "'><mutatedClass>com.x." + name + "</mutatedClass><mutatedMethod>save</mutatedMethod>"
				+ "<lineNumber>3</lineNumber><description>removed call</description></mutation>";
	}

	private void write(String file, String content) throws IOException {
		Path path = project.resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}

	private String printed() {
		return output.toString(StandardCharsets.UTF_8);
	}
}
