// P-13.9 – Sınavın kurallarının testleri: Maven'ın yerine hazır cevaplar
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

class TestExamTest {

	private static final Requirements REQUIREMENTS = Requirements.read(Path.of("../docs/requirements.md"));
	private static final String CODE = """
			package com.muhammedsabri.ai;
			class ATest {
				@Test @DisplayName("FR-MKT-09 a") void adds() { }
			}
			""";
	private static final Mutant NAME = new Mutant(3, "removed call", false);
	private static final Mutant RETURN = new Mutant(4, "null return", true);
	private static final CodeGap GAP = new CodeGap("com.x.Sector", "save", List.of(NAME, RETURN), false);
	private static final String PASSING = "<testsuite tests='1' skipped='0'><testcase name='adds'/></testsuite>";
	private static final String FAILING = "<testsuite tests='1' skipped='0'><testcase name='adds'>"
			+ "<failure type='AssertionError' message='beklenen: &quot;  a&quot;&#10; gelen: 2&#10;&#9;at com.x.Y.lambda$z$1(Y.java:3)&#10;&#9;at com.x.Q.r(Q.java:9)'/></testcase></testsuite>";

	@TempDir
	private Path project;

	private final List<String> commands = new ArrayList<>();
	private final Deque<Answer> answers = new ArrayDeque<>();
	// Son çalıştırılan test dosyası.
	private String source;

	// file: Maven'ın yazacağı rapor, yoksa null.
	private record Answer(Result result, String file, String content) {
	}

	@BeforeEach
	void setUp() throws IOException {
		Files.createDirectories(project.resolve("src/main/java/com/x"));
		Files.writeString(project.resolve("src/main/java/com/x/Sector.java"),
				"class Sector {\n\tvoid save() {\n\t\tname();\n\t\tdone();\n\t}\n}\n");
	}

	@Test
	@DisplayName("NFR-CI-09 sağlam kodda 3 kez geçen ve bozmayı yakalayan test sınavı geçer, kapattığı bozma yazılır")
	void passes() throws Exception {
		runs(PASSING, PASSING, PASSING);
		// "Sector*" kalıbı benzer adlı sınıfı da getirir. Oradaki eş bozmanın kaçması bu boşluğun sayısını değiştirmez.
		Files.copy(project.resolve("src/main/java/com/x/Sector.java"), project.resolve("src/main/java/com/x/SectorOther.java"));
		mutations(mutation("KILLED", NAME), mutation("SURVIVED", RETURN), mutation("SURVIVED", NAME).replace("x.Sector", "x.SectorOther"));

		ExamResult result = exam();

		assertEquals(new ExamResult(Outcome.PASSED, "3 kez geçti, 2 bozmanın 1 tanesini yakaladı", List.of(NAME)), result);
		assertTrue(result.isPassed());
		assertEquals("test -Dtest=ATest", commands.get(0));
		assertEquals(List.of("surefire:test -Dtest=ATest", "surefire:test -Dtest=ATest"), commands.subList(1, 3));
		assertTrue(commands.get(3).startsWith("-Pmutasyon pitest:mutationCoverage -DtargetClasses=com.x.Sector* "
				+ "-DtargetTests=com.muhammedsabri.ai.ATest "), commands.get(3));
	}

	@Test
	@DisplayName("NFR-SEC-02 yasak kod içeren test hiç çalıştırılmaz")
	void neverRunsRejectedCode() {
		ExamResult result = exam(CODE.replace("{ }", "{ System.exit(0); }"));
		assertEquals(Outcome.REJECTED, result.outcome());
		assertEquals("System kullanılamaz", result.message());
		assertEquals(List.of(), commands);
	}

	// Maven'ın gerçek çıktısı: ayrıntı satırlarının başında [ERROR] yoktur.
	@Test
	@DisplayName("NFR-CI-09 derlenmeyen testin hatası ayrıntısıyla, dosya yolu kısaltılarak geri verilir")
	void reportsCompileError() {
		fails("""
				[INFO] Compiling 110 source files
				[ERROR] COMPILATION ERROR :\s
				[INFO] -------------------------------------------------------------
				[ERROR] /C:/proje/src/test/java/com/muhammedsabri/ai/ATest.java:[30,33] cannot find symbol
				  symbol:   method getName()
				  location: variable saved of type com.muhammedsabri.dto.DtoSector
				[INFO] 1 error
				[ERROR] BUILD FAILURE
				[ERROR] Failed to execute goal compiler
				""");
		assertEquals(ExamResult.of(Outcome.NOT_COMPILED, """
				ATest.java:[30,33] cannot find symbol
				symbol:   method getName()
				location: variable saved of type com.muhammedsabri.dto.DtoSector"""), exam());
	}

	@Test
	@DisplayName("NFR-CI-09 bozulmamış kodda kırılan test FAILED olur, bozma denemesine geçilmez")
	void reportsFailureOnHealthyCode() {
		runs(FAILING);
		assertEquals(ExamResult.of(Outcome.FAILED,
				"Test bozulmamış kodda kırıldı.\nadds: AssertionError beklenen: \"  a\" gelen: 2"), exam());
		assertEquals(1, commands.size());
	}

	@Test
	@DisplayName("NFR-TST-08 / NFR-CI-09 üçüncü çalışmada kırılan test kararsızdır")
	void reportsUnstableTest() {
		runs(PASSING, PASSING, FAILING);
		ExamResult result = exam();
		assertEquals(Outcome.UNSTABLE, result.outcome());
		assertTrue(result.message().startsWith("Test 3. çalışmada kırıldı."), result.message());
	}

	@Test
	@DisplayName("NFR-CI-09 bitmeyen ve atlanan test sınavı geçemez")
	void reportsEndlessAndSkippedTest() {
		answers.add(new Answer(new Result(-1, "", false), null, null));
		assertEquals(ExamResult.of(Outcome.UNSTABLE, "Test 3 dakikada bitmedi"), exam());
		runs(PASSING.replace("skipped='0'", "skipped='1'"));
		assertEquals(ExamResult.of(Outcome.UNSTABLE, "Atlanan test var: 1"), exam());
		runs(PASSING, PASSING, PASSING);
		answers.add(new Answer(new Result(-1, "", false), null, null));
		assertEquals(ExamResult.of(Outcome.UNSTABLE, "Bozma denemesi 3 dakikada bitmedi"), exam());
	}

	@Test
	@DisplayName("NFR-CI-09 kod bozulunca da geçen test elenir, yakalaması gereken bozmalar söylenir")
	void reportsUselessTest() {
		runs(PASSING, PASSING, PASSING);
		mutations(mutation("NO_COVERAGE", NAME), mutation("SURVIVED", RETURN));
		assertEquals(ExamResult.of(Outcome.USELESS, "Kod bozulunca test yine geçti. Yakalanması gereken bozmalar:\n"
				+ "satır 3: removed call\nsatır 4: null return"), exam());
	}

	@Test
	@DisplayName("NFR-CI-09 aynı satırdaki iki eş bozmadan biri yakalanınca sadece biri kapanmış sayılır")
	void countsTwinMutantsSeparately() {
		runs(PASSING, PASSING, PASSING);
		mutations(mutation("KILLED", NAME), mutation("SURVIVED", NAME));
		CodeGap twins = new CodeGap("com.x.Sector", "save", List.of(NAME, NAME), false);
		assertEquals(List.of(NAME), new TestExam(project, REQUIREMENTS, this::answer).take(CODE, twins).closed());
	}

	@Test
	@DisplayName("NFR-CI-06 projenin veya Maven'ın hatası testin suçu sayılmaz, ajan durur")
	void stopsOnForeignProblem() {
		fails("[ERROR] COMPILATION ERROR : \n[ERROR] /src/main/java/com/x/Sector.java:[1,1] bozuk\n");
		assertThrows(AgentException.class, this::exam);
		fails("[INFO] indiriliyor\n[ERROR] Could not transfer artifact\n");
		assertEquals("Maven test çalıştıramadı: [ERROR] Could not transfer artifact",
				assertThrows(AgentException.class, this::exam).getMessage());
		runs(PASSING, PASSING, PASSING);
		fails("[ERROR] Coverage generation minion exited abnormally\n");
		assertThrows(AgentException.class, this::exam);
	}

	@Test
	@DisplayName("NFR-CI-09 çalıştırılabilen testi olmayan sınıf reddedilir")
	void rejectsClassWithoutRunnableTest() {
		answers.add(new Answer(new Result(0, "[INFO] Tests run: 0, Failures: 0\n[INFO] BUILD SUCCESS\n", true), null, null));
		assertEquals(Outcome.REJECTED, exam().outcome());
	}

	@Test
	@DisplayName("NFR-CI-09 sınav bitince test ve derlenmişi silinir, ajan durduğunda da")
	void leavesNothingBehind() throws Exception {
		Path compiled = project.resolve("target/test-classes/com/muhammedsabri/ai");
		Files.createDirectories(compiled);
		for (String name : List.of("ATest.class", "ATest$1.class", "ATestOther.class")) {
			Files.writeString(compiled.resolve(name), "");
		}
		fails("[ERROR] ağ yok\n");
		assertThrows(AgentException.class, this::exam);
		assertFalse(Files.exists(project.resolve("src/test/java/com/muhammedsabri/ai/ATest.java")));
		try (var files = Files.list(compiled)) {
			assertEquals(List.of("ATestOther.class"), files.map(file -> file.getFileName().toString()).toList());
		}
	}

	@Test
	@DisplayName("NFR-CI-09 var olan testin üstüne yazılmaz")
	void keepsExistingTest() throws Exception {
		Path existing = project.resolve("src/test/java/com/muhammedsabri/ai/ATest.java");
		Files.createDirectories(existing.getParent());
		Files.writeString(existing, "eski");
		assertEquals(Outcome.REJECTED, exam().outcome());
		assertEquals("eski", Files.readString(existing));
		assertEquals(List.of(), commands);
	}

	// ---- API testi ----

	private static final RuleGap RULE = new RuleGap("FR-MKT-09", "Ad benzersizdir (409)", "");
	private static final String API_CODE = """
			package com.muhammedsabri.ai;
			import com.muhammedsabri.support.AuthIntegrationTest;
			class ATest extends AuthIntegrationTest {
				@Test @DisplayName("FR-MKT-09 a") void adds() {
					mockMvc.perform(x()).andExpect(status().isConflict()).andExpect(jsonPath("$.data.name").value("a"));
				}
			}
			""";

	@Test
	@DisplayName("NFR-CI-09 API testinde mutasyon yerine beklenen değerler yanlış yapılır: kopyalar kırılır, tekrarlar geçerse test geçer")
	void passesApiTest() {
		runs(PASSING, cases("addsTekrar2", false, "addsTekrar3", false, "addsYanlis1", true, "addsYanlis2", true));
		assertEquals(new ExamResult(Outcome.PASSED, "3 kez geçti, 2 denetimin her biri yanlış değerle kırıldı", List.of()),
				apiExam(API_CODE));
		assertEquals(List.of("test -Dtest=ATest", "test -Dtest=ATest"), commands);
		assertTrue(source.contains("status().is(418)"), source);
		assertFalse(Files.exists(project.resolve("src/test/java/com/muhammedsabri/ai/ATest.java")));
	}

	@Test
	@DisplayName("NFR-CI-09 yanlış değer beklerken de geçen veya hiç çalışmayan denetim testi eler")
	void reportsUselessCheck() {
		runs(PASSING, cases("addsTekrar2", false, "addsTekrar3", false, "addsYanlis1", true, "addsYanlis2(String)[1]", true,
				"addsYanlis2(String)[2]", false));
		ExamResult result = apiExam(API_CODE);
		assertEquals(Outcome.USELESS, result.outcome());
		assertTrue(result.message().endsWith(":\njsonPath(\"$.data.name\").value(\"a\")"), result.message());

		runs(PASSING, cases("addsTekrar2", false, "addsTekrar3", false, "addsYanlis2", true));
		assertTrue(apiExam(API_CODE).message().endsWith(":\nstatus().isConflict()"));
	}

	@Test
	@DisplayName("NFR-TST-08 / NFR-CI-09 aynı veritabanında tekrarlanınca kırılan API testi kararsızdır, sadece tekrarın hatası söylenir")
	void reportsTestThatCannotRepeat() {
		runs(PASSING, cases("addsTekrar2", true, "addsTekrar3", false, "addsYanlis1", true, "addsYanlis2", true));
		ExamResult result = apiExam(API_CODE);
		assertEquals(Outcome.UNSTABLE, result.outcome());
		assertTrue(result.message().contains("newCode()"), result.message());
		assertTrue(result.message().contains("\naddsTekrar2: "), result.message());
		assertFalse(result.message().contains("Yanlis"), result.message());

		runs(PASSING, cases("addsTekrar2", false, "addsYanlis1", true, "addsYanlis2", true));
		assertEquals(Outcome.UNSTABLE, apiExam(API_CODE).outcome());
	}

	@Test
	@DisplayName("NFR-CI-09 yanlış değerli kopyalar bitmez veya derlenmezse API testi geçemez, nedeni söylenir")
	void reportsBrokenCopies() {
		runs(PASSING);
		answers.add(new Answer(new Result(-1, "", false), null, null));
		assertEquals(ExamResult.of(Outcome.UNSTABLE, "Yanlış değer denemesi 3 dakikada bitmedi"), apiExam(API_CODE));
		runs(PASSING);
		fails("[ERROR] COMPILATION ERROR : \n[ERROR] /src/ATest.java:[9,1] incompatible types\n[ERROR] BUILD FAILURE\n");
		assertEquals(ExamResult.of(Outcome.REJECTED, "Java denetimlerin beklenen değerini değiştiremedi, denetimleri daha sade yaz.\n"
				+ "ATest.java:[9,1] incompatible types"), apiExam(API_CODE));
	}

	// Gerçek hata: container içinden Docker'ın açtığı kapıya ulaşılamadı. Ajan bunu testin suçu sanıp LLM'e üç kez sormuştu.
	@Test
	@DisplayName("NFR-CI-06 / NFR-CI-09 uygulama test ortamında açılamazsa ajan asıl nedeni yazıp durur, test suçlanmaz")
	void stopsWhenApplicationCannotStart() {
		String noDocker = """
				<testsuite tests='1' skipped='0'><testcase name='adds'><error type='java.lang.IllegalStateException'
				message='Failed to load ApplicationContext for [x]'>java.lang.IllegalStateException: Failed to load
				\tat a.B.c(B.java:1)
				Caused by: BeanCreationException: postgresContainer
				Caused by: java.lang.IllegalStateException: Could not connect to Ryuk
				\tat d.E.f(E.java:2)
				\t... 10 more
				</error></testcase></testsuite>""";
		String message = "Uygulama test ortamında açılamadı: Caused by: java.lang.IllegalStateException: Could not connect to Ryuk";
		runs(noDocker);
		assertEquals(message, assertThrows(AgentException.class, () -> apiExam(API_CODE)).getMessage());
		runs(PASSING, noDocker);
		assertEquals(message, assertThrows(AgentException.class, () -> apiExam(API_CODE)).getMessage());
		assertFalse(Files.exists(project.resolve("src/test/java/com/muhammedsabri/ai/ATest.java")));
	}

	@Test
	@DisplayName("NFR-CI-09 cevabı denetlemeyen API testi hiç çalıştırılmaz")
	void rejectsApiTestWithoutCheck() {
		ExamResult result = apiExam(API_CODE.replaceFirst("(?s)mockMvc.*?;", "assertThat(true).isTrue();"));
		assertEquals(Outcome.REJECTED, result.outcome());
		assertTrue(result.message().endsWith(": adds"), result.message());
		assertEquals(List.of(), commands);
	}

	private ExamResult apiExam(String code) {
		return new TestExam(project, REQUIREMENTS, this::answer).take(code, RULE);
	}

	// Ad ve kırılıp kırılmadığı, sırayla.
	private static String cases(Object... cases) {
		StringBuilder report = new StringBuilder("<testsuite tests='1' skipped='0'>");
		for (int i = 0; i < cases.length; i += 2) {
			report.append("<testcase name='").append(cases[i]).append("'>").append((boolean) cases[i + 1] ? "<failure/>" : "")
					.append("</testcase>");
		}
		return report.append("</testsuite>").toString();
	}

	private ExamResult exam() {
		return exam(CODE);
	}

	private ExamResult exam(String code) {
		return new TestExam(project, REQUIREMENTS, this::answer).take(code, GAP);
	}

	private Result answer(java.time.Duration limit, String... args) {
		commands.add(String.join(" ", args));
		try {
			source = Files.readString(project.resolve("src/test/java/com/muhammedsabri/ai/ATest.java"));
		} catch (IOException e) {
			throw new AssertionError("Test projede değil", e);
		}
		Answer answer = answers.remove();
		if (answer.file() != null) {
			try {
				Path file = project.resolve(answer.file());
				Files.createDirectories(file.getParent());
				Files.writeString(file, answer.content());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return answer.result();
	}

	private void runs(String... reports) {
		for (String report : reports) {
			answers.add(new Answer(new Result(report.contains("<failure") || report.contains("<error") ? 1 : 0, "", true),
					"target/surefire-reports/TEST-com.muhammedsabri.ai.ATest.xml", report));
		}
	}

	private void fails(String output) {
		answers.add(new Answer(new Result(1, output, true), null, null));
	}

	private void mutations(String... mutations) {
		answers.add(new Answer(new Result(0, "", true), "target/sinav/mutations.xml",
				"<mutations>" + String.join("", mutations) + "</mutations>"));
	}

	private static String mutation(String status, Mutant mutant) {
		return "<mutation status='" + status + "'><mutatedClass>com.x.Sector</mutatedClass><mutatedMethod>save</mutatedMethod>"
				+ "<lineNumber>" + mutant.line() + "</lineNumber><description>" + mutant.change() + "</description></mutation>";
	}
}
