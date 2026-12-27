// P-13.11 – repair-tests komutunun testleri: gerçek git, sahte LLM ve sahte Maven
package com.muhammedsabri.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.repair.FakeProject;
import com.muhammedsabri.agent.testwriter.Build.Result;

import dev.langchain4j.agent.tool.ToolExecutionRequest;

class RepairTestsTest {

	private static final String CLASS = FakeProject.CLASS;
	private static final String RENAMED = "cannot find symbol\n  symbol:   method buy(long)\n  location: variable service of type "
			+ "com.muhammedsabri.service.impl.OrderServiceImpl";

	@TempDir
	private Path folder;
	private FakeProject project;
	private String baseSha;
	private final ScriptedLlm llm = new ScriptedLlm();
	private final ByteArrayOutputStream output = new ByteArrayOutputStream();

	@BeforeEach
	void createProject() throws Exception {
		project = new FakeProject(folder);
		git("init", "-q");
		git("add", ".");
		git("commit", "-q", "-m", "ilk");
		baseSha = git("rev-parse", "HEAD");
	}

	@AfterEach
	void projectIsUnchanged() {
		assertEquals(FakeProject.CODE, project.read(FakeProject.TEST));
	}

	private String git(String... args) throws Exception {
		List<String> command = new ArrayList<>(List.of("git", "-c", "user.name=test", "-c", "user.email=test@example.com", "-c",
				"core.autocrlf=false", "-c", "commit.gpgsign=false"));
		command.addAll(List.of(args));
		Process process = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).start();
		String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
		assertEquals(0, process.waitFor(), text);
		return text;
	}

	private String repair() {
		return repair("--base-sha=" + baseSha);
	}

	private String repair(String... args) {
		List<String> all = new ArrayList<>(List.of("--project=" + folder, "--output=" + folder.resolve("cikti")));
		all.addAll(List.of(args));
		new RepairTests(RepairTestsOptions.parse(all.toArray(String[]::new)), () -> List.of(ScriptedLlm.provider("Model", llm, null)),
				project, new Mask(Map.of("GEMINI_API_KEY", "gizli-anahtar")), new PrintStream(output, true, StandardCharsets.UTF_8)).run();
		return project.read("cikti/report.md").replace("\u200B", "");
	}

	private boolean isRepaired() {
		return Files.exists(folder.resolve("cikti").resolve(FakeProject.TEST));
	}

	private static ToolExecutionRequest edit(String before, String after) {
		return ScriptedLlm.call("repair_test", Map.of("edits", List.of(Map.of("old", before, "new", after)), "explanation", "Metodun adı değişti."));
	}

	private String lastQuestion() {
		return llm.questions().getLast().toString();
	}

	// buy metodunun adı placeOrder oldu.
	private void renameMethod() {
		project.answer = command -> {
			String code = project.read(FakeProject.TEST);
			if (command.startsWith("surefire")) {
				return project.report(CLASS, "buys", "sells");
			}
			return command.startsWith("-Pmutasyon") ? project.mutations("buys") : code.contains("service.buy(")
					? FakeProject.compileError(FakeProject.TEST, 16, RENAMED) : FakeProject.OK;
		};
	}

	private void failsWith(String message) {
		project.report(CLASS, "buys failure " + message, "sells");
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys failure " + message, "sells") : FakeProject.OK;
	}

	@Test
	@DisplayName("NFR-CI-10 adı değişen metodu kullanan test onarılır, sadece o ad değişir")
	void repairsRenamedMethod() {
		renameMethod();
		llm.calls(edit("service.buy(", "service.placeOrder("));
		String report = repair();
		assertEquals(FakeProject.CODE.replace("service.buy(", "service.placeOrder("), project.read("cikti/" + FakeProject.TEST));
		assertTrue(report.contains("1 test uyumsuz. Pipeline kırmızı kalır"), report);
		assertTrue(report.contains("```diff\n- service.buy(\n+ service.placeOrder(\n```"), report);
		assertTrue(report.contains("3 kez geçti, OrderServiceImpl bozulunca 1 test kırıldı"), report);
		assertTrue(lastQuestion().contains("method buy(long)"));
	}

	@Test
	@DisplayName("NFR-CI-10 beklenen değeri değiştiren öneri sınava girmeden reddedilir, LLM'e nedeni yazılır")
	void rejectsChangedValue() {
		renameMethod();
		llm.calls(edit("service.buy(7L)).isEqualTo(\"98998\")", "service.placeOrder(7L)).isEqualTo(\"98999\")"));
		llm.calls(edit("98998", "98999")).calls(edit("isEqualTo(\"98998\")", "isNotNull()"));
		String report = repair();
		assertFalse(isRepaired());
		assertEquals(List.of("test-compile"), project.commands);
		assertTrue(lastQuestion().contains("buys: beklenti silindi, yeri ya da içeriği değişti"), lastQuestion());
		assertTrue(report.contains("3 denemede onarılamadı"), report);
	}

	@Test
	@DisplayName("NFR-SEC-02 onarıma eklenen yasak kod çalıştırılmaz")
	void rejectsForbiddenCode() {
		renameMethod();
		llm.calls(edit("assertThat(service.buy(", "System.getenv(); assertThat(service.placeOrder("));
		llm.calls(edit("service.buy(", "service.placeOrder("));
		repair();
		assertTrue(isRepaired());
		assertTrue(lastQuestion().contains("System kullanılamaz"), lastQuestion());
	}

	@Test
	@DisplayName("NFR-CI-10 kod bozulmuşsa teste dokunulmaz, olası neden yazılır")
	void explainsBrokenCode() {
		failsWith("beklenen 98998 gelen 98997");
		llm.says("OrderServiceImpl komisyonu iki kez düşüyor.");
		String report = repair();
		assertFalse(isRepaired());
		assertEquals(1, llm.questions().size());
		assertTrue(report.contains("🔴 Kod bozulmuş | OrderServiceImplTest: buys | AssertionError: beklenen 98998 gelen 98997"), report);
		assertTrue(report.contains("OrderServiceImpl komisyonu iki kez düşüyor."), report);
		assertTrue(lastQuestion().contains("ERROR komisyon hesaplanamadı"));
		assertTrue(output.toString(StandardCharsets.UTF_8).contains("::warning title=Kırılan test::1 kod bozulmuş. Olası neden: "));
	}

	@Test
	@DisplayName("NFR-CI-10 kararsız test onarılmaz")
	void reportsUnstableTest() {
		project.report(CLASS, "buys failure x", "sells");
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys") : FakeProject.OK;
		assertTrue(repair().contains("🟡 Kararsız | OrderServiceImplTest: buys"));
		assertFalse(isRepaired());
	}

	@Test
	@DisplayName("NFR-CI-10 gereksinimi değişen test yeni metne göre yazılır, kodun verdiği sonuç LLM'e söylenmez")
	void rewritesForChangedRule() {
		project.write("docs/requirements.md", project.read("docs/requirements.md").replace("| Alım | — | Komisyon binde 1", "| Alım | — | Komisyon binde 2"));
		failsWith("beklenen 98998 gelen 97996");
		project.answer = command -> command.startsWith("-Pmutasyon") ? project.mutations("buys") : !command.startsWith("surefire") ? FakeProject.OK
				: project.read(FakeProject.TEST).contains("97996") ? project.report(CLASS, "buys", "sells")
						: project.report(CLASS, "buys failure x", "sells");
		llm.calls(edit("98998", "97996"));
		String report = repair();
		assertTrue(isRepaired());
		assertTrue(report.contains("🔧 Gereksinim değişmiş | OrderServiceImplTest: buys"), report);
		assertTrue(lastQuestion().contains("Eski FR-TRD-01 Alım | Yetki: — | Kabul kriteri: Komisyon binde 1"), lastQuestion());
		assertTrue(lastQuestion().contains("Yeni FR-TRD-01 Alım | Yetki: — | Kabul kriteri: Komisyon binde 2"));
		assertFalse(lastQuestion().contains("97996"));
	}

	@Test
	@DisplayName("NFR-CI-10 yeni gereksinime göre yazılan test kodda kırılıyorsa onarım önerilmez")
	void reportsCodeBehindRule() {
		project.write("docs/requirements.md", project.read("docs/requirements.md").replace("| Alım | — | Komisyon binde 1", "| Alım | — | Komisyon binde 2"));
		failsWith("x");
		llm.calls(edit("98998", "97996")).says("Oran 3 yazılmış.");
		String report = repair();
		assertFalse(isRepaired());
		// LLM'e onarım için ikinci bir hak verilmez, sadece olası neden sorulur.
		assertEquals(2, llm.questions().size());
		assertTrue(report.contains("Kod yeni gereksinimi karşılamıyor olabilir."), report);
		assertTrue(report.contains("Oran 3 yazılmış."), report);
	}

	@Test
	@DisplayName("NFR-CI-10 ad değişikliğinin arkasındaki hata onarımla gizlenmez, nedeni sorulur")
	void findsBugBehindRename() {
		renameMethod();
		var healthy = project.answer;
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys failure 98997 geldi", "sells") : healthy.apply(command);
		llm.calls(edit("service.buy(", "service.placeOrder(")).says("Komisyon iki kez düşülüyor.");
		String report = repair();
		assertFalse(isRepaired());
		assertEquals(2, llm.questions().size());
		assertTrue(lastQuestion().contains("98997 geldi"), lastQuestion());
		assertTrue(report.contains("Derleme düzeldi ama test kırılıyor, kod bozulmuş olabilir. OrderServiceImplTest buys: "), report);
		assertTrue(report.contains("Komisyon iki kez düşülüyor."), report);
		assertTrue(output.toString(StandardCharsets.UTF_8).contains("::warning title=Kırılan test::1 test uyumsuz, onarılınca da kırılıyor: kod bozulmuş olabilir. Olası neden: "));
	}

	@Test
	@DisplayName("NFR-CI-10 eski gereksinim okunamazsa beklenti serbest kalmaz, rapora yazılır")
	void worksWithoutBaseSha() {
		project.write("docs/requirements.md", project.read("docs/requirements.md").replace("binde 1", "binde 2"));
		failsWith("x");
		String report = repair(new String[0]);
		assertTrue(report.contains("🔴 Kod bozulmuş"), report);
		assertTrue(report.contains("eski metni okunamadı (--base-sha verilmedi)"), report);
	}

	@Test
	@DisplayName("NFR-CI-07 / NFR-CI-10 LLM'e ulaşılamazsa durum yine yazılır, onarım olmaz")
	void reportsWithoutLlm() {
		renameMethod();
		llm.goesDown();
		String report = repair();
		assertFalse(isRepaired());
		assertTrue(report.contains("🔧 Test uyumsuz | OrderServiceImplTest: buys"), report);
		assertTrue(report.contains("LLM'e sorulamadı"), report);
	}

	@Test
	@DisplayName("NFR-CI-10 derlenmeyen ortak sınıf ve E2E testi onarılmaz, nedeni yazılır")
	void skipsSharedClasses() {
		String support = "src/test/java/com/muhammedsabri/support/TestData.java";
		project.write(support, "package com.muhammedsabri.support;\nclass TestData {\n}\n");
		Result broken = FakeProject.compileError(support, 2, RENAMED);
		project.answer = command -> broken;
		String report = repair();
		assertEquals(List.of(), llm.questions());
		assertTrue(report.contains("| TestData | TestData: ortak sınıf ya da okunamayan dosya, elle düzeltilmeli |"), report);
	}

	@Test
	@DisplayName("NFR-CI-10 kırılan test yoksa LLM'e sorulmaz")
	void reportsNothingBroken() {
		assertTrue(repair().contains("Kırılan test bulunamadı"));
		assertEquals(List.of(), llm.questions());
	}
}
