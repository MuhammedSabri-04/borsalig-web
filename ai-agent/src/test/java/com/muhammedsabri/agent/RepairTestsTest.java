// P-13.11, P-13.12 – repair-tests komutunun testleri: gerçek git, sahte LLM ve sahte Maven
package com.muhammedsabri.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
		project.git("init", "-q");
		baseSha = project.commit();
	}

	@AfterEach
	void projectIsUnchanged() {
		assertEquals(FakeProject.CODE, project.read(FakeProject.TEST));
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

	// Son yeşil çalışmada test 98997 bekliyordu, bugün 98998 bekliyor.
	private void editTest() throws Exception {
		project.write(FakeProject.TEST, FakeProject.CODE.replace("98998", "98997"));
		baseSha = project.commit();
		project.write(FakeProject.TEST, FakeProject.CODE);
		failsWith("beklenen 98998 gelen 98997");
	}

	@Test
	@DisplayName("NFR-CI-10 testin kendisi değiştiyse rapor farkını gösterir, teste dokunulmaz")
	void showsEditedTest() throws Exception {
		editTest();
		project.commit();
		llm.says("Testin beklediği değer komisyonla uyuşmuyor.");
		String report = repair();
		assertFalse(isRepaired());
		assertEquals(1, llm.questions().size());
		assertTrue(report.contains("✏️ Test değişmiş | OrderServiceImplTest: buys | "), report);
		assertTrue(report.contains("```diff\n- assertThat(service.buy(7L)).isEqualTo(\"98997\");\n+ assertThat(service.buy(7L)).isEqualTo(\"98998\");\n```"), report);
		assertTrue(report.contains("Uygulama kodu (`src/main`, `frontend/src`) aynı"), report);
		assertTrue(lastQuestion().contains("+ assertThat(service.buy(7L)).isEqualTo(\"98998\");"), lastQuestion());
		assertTrue(lastQuestion().contains("Uygulama kodu değişmedi."), lastQuestion());
		assertTrue(output.toString(StandardCharsets.UTF_8).contains("::warning title=Kırılan test::1 test değişmiş. Olası neden: "));
	}

	@Test
	@DisplayName("NFR-CI-10 kod da değiştiyse rapor suçu teste atmaz")
	void showsEditedTestAndCode() throws Exception {
		editTest();
		project.write("src/main/java/com/muhammedsabri/service/impl/OrderServiceImpl.java", "class OrderServiceImpl {\n\tint rate;\n}\n");
		project.commit();
		llm.says("x");
		String report = repair();
		assertTrue(report.contains("✏️ Test değişmiş"), report);
		assertTrue(report.contains("Uygulama kodu da değişti: hangisinin yanlış olduğuna gereksinime bakarak karar ver."), report);
		assertTrue(lastQuestion().contains("int rate;"), lastQuestion());
	}

	@Test
	@DisplayName("NFR-CI-10 gereksinimle birlikte düzenlenen test gereksinim değişmiş sayılır")
	void changedRuleComesBeforeEditedTest() throws Exception {
		editTest();
		project.write("docs/requirements.md", project.read("docs/requirements.md").replace("| Alım | — | Komisyon binde 1", "| Alım | — | Komisyon binde 2"));
		project.commit();
		llm.goesDown();
		assertTrue(repair().contains("🔧 Gereksinim değişmiş | OrderServiceImplTest: buys"));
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

	// ---- E2E (P-13.12) ----

	private static final String TRADING = "src/test/java/com/muhammedsabri/e2e/TradingE2ETest.java";
	private static final String AUTH = "src/test/java/com/muhammedsabri/e2e/AuthE2ETest.java";
	private static final String SHARED = "src/test/java/com/muhammedsabri/support/E2ETest.java";
	private static final String PAGE = "frontend/src/pages/OrderForm.jsx";
	private static final String TRADING_CLASS = "com.muhammedsabri.e2e.TradingE2ETest";
	private static final String AUTH_CLASS = "com.muhammedsabri.e2e.AuthE2ETest";

	private static final String OLD_PAGE = """
			<Input data-testid="login-email" />
			<p />
			<Button data-testid="order-submit">
			<p />
			<b data-testid="order-total">
			""";

	private static String missing(String testId) {
		return "Expected condition failed: waiting for element found by By.cssSelector: [data-testid=&apos;" + testId + "&apos;] to be clickable";
	}

	// Sayfası, ortak sınıfı ve iki E2E testi olan proje. page: değişiklikten sonraki sayfa.
	private void changePage(String page) throws Exception {
		project.write(PAGE, OLD_PAGE);
		project.write("target/classes/static/index.html", "sayfa");
		project.write(SHARED, """
				package com.muhammedsabri.support;
				public abstract class E2ETest {
					protected void login(String email) {
						type("login-email", email);
					}
				}
				""");
		project.write(TRADING, """
				package com.muhammedsabri.e2e;
				import com.muhammedsabri.support.E2ETest;
				class TradingE2ETest extends E2ETest {
					@Test
					@DisplayName("FR-TRD-01 alım nakdi düşürür")
					void alim() {
						login("a");
						click("order-submit");
						assertEquals("98.998", text("order-total"));
					}
				}
				""");
		project.write(AUTH, """
				package com.muhammedsabri.e2e;
				class AuthE2ETest extends E2ETest {
					@Test
					@DisplayName("FR-AUTH-01 girişte form yok")
					void giris() {
						login("a");
						assertFalse(exists("order-submit"));
					}
				}
				""");
		project.git("add", "frontend");
		baseSha = project.commit();
		project.write(PAGE, page);
		project.git("commit", "-q", "-a", "--allow-empty", "-m", "arayüz");
	}

	// Yeni kimlik testte yazınca geçer, beklenen değer yanlış yapılınca kırılır.
	private void passesWith(String testId) {
		project.report(TRADING_CLASS, "alim error " + missing("order-submit"));
		project.answer = command -> {
			if (!command.startsWith("surefire")) {
				return FakeProject.OK;
			}
			String trading = project.read(TRADING);
			boolean isHealthy = trading.contains(testId);
			boolean isWrong = trading.contains("Assertions.assertNotEquals") || project.read(AUTH).contains("Assertions.assertTrue");
			Result result = project.report(TRADING_CLASS, isHealthy && !trading.contains("assertNotEquals") ? "alim"
					: "alim error " + missing("order-submit"));
			project.report(AUTH_CLASS, project.read(AUTH).contains("Assertions.assertTrue") ? "giris failure x" : "giris");
			return isWrong ? FakeProject.FAILED : result;
		};
	}

	private static ToolExecutionRequest match(String before, String after) {
		return ScriptedLlm.call("match_ids", Map.of("matches", List.of(Map.of("old", before, "new", after)), "explanation", "Düğmenin kimliği değişti."));
	}

	@Test
	@DisplayName("NFR-CI-10 adı değişen data-testid testlerde düzelir, kırılmayan testte de")
	void repairsRenamedTestId() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-send"));
		passesWith("order-send");
		project.write("target/e2e/TradingE2ETest-alim.txt", "Adres: /varliklar/3\nTarayıcı konsolu: gizli-anahtar");
		llm.calls(match("order-submit", "order-send"));
		String trading = project.read(TRADING);
		String auth = project.read(AUTH);
		String report = repair();
		assertEquals(trading.replace("order-submit", "order-send"), project.read("cikti/" + TRADING));
		assertEquals(auth.replace("order-submit", "order-send"), project.read("cikti/" + AUTH));
		assertFalse(Files.exists(folder.resolve("cikti/" + SHARED)));
		assertEquals(trading, project.read(TRADING));
		assertEquals(auth, project.read(AUTH));
		// Kimlik kodda artık yok, kırık test ayırma için tekrarlanmaz: ilk çalışma sınavındır.
		assertEquals("test-compile", project.commands.get(1));
		assertTrue(project.commands.get(2).contains("AuthE2ETest#giris") && project.commands.get(2).contains("TradingE2ETest#alim"), project.commands.toString());
		// 3 doğru, 1 yanlış değerle: iki dosya hep birlikte çalışır.
		assertEquals(4, project.commands.stream().filter(command -> command.startsWith("surefire")).count(), project.commands.toString());
		assertTrue(report.contains("3 kez geçti, 2 testin beklenen değeri yanlış yapılınca hepsi kırıldı"), report);
		assertTrue(report.contains("🔧 Test uyumsuz | TradingE2ETest: alim | order-submit kimliği arayüzde artık yok, aynı yere eklenen: order-send"), report);
		assertTrue(report.contains("```diff\n- \"order-submit\"\n+ \"order-send\"\n```"), report);
		assertTrue(lastQuestion().contains("order-submit → order-send"), lastQuestion());
		assertTrue(lastQuestion().contains("Adres: /varliklar/3\nTarayıcı konsolu: ***"), lastQuestion());
	}

	@Test
	@DisplayName("NFR-CI-10 kimlik yardımcı metottaysa onu çağıran test sınava girer")
	void examinesTestThatCallsHelper() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-send"));
		passesWith("order-send");
		project.write(AUTH, """
				package com.muhammedsabri.e2e;
				class AuthE2ETest extends E2ETest {
					@Test
					@DisplayName("FR-AUTH-02 kimliği kullanmayan test")
					void once() {
						assertFalse(exists("order-total"));
					}
					@Test
					@DisplayName("FR-AUTH-01 emirden sonra form yok")
					void giris() {
						emirVer();
						assertFalse(exists("order-total"));
					}
					private void emirVer() {
						gonder();
					}
					private void gonder() {
						click("order-submit");
					}
				}
				""");
		llm.calls(match("order-submit", "order-send"));
		String report = repair();
		assertTrue(project.commands.get(2).contains("AuthE2ETest#giris"), project.commands.toString());
		assertTrue(project.read("cikti/" + AUTH).contains("click(\"order-send\")"));
		assertTrue(report.contains("3 kez geçti, 2 testin beklenen değeri yanlış yapılınca hepsi kırıldı"), report);
		assertFalse(report.contains("çalıştırılmadı"), report);
	}

	@Test
	@DisplayName("NFR-CI-10 ortak E2ETest sınıfındaki kimlik de düzelir")
	void repairsSharedClass() throws Exception {
		changePage(OLD_PAGE.replace("login-email", "login-mail"));
		project.report(TRADING_CLASS, "alim error " + missing("login-email"));
		project.answer = command -> !command.startsWith("surefire") ? FakeProject.OK
				: project.read(TRADING).contains("assertNotEquals") || !project.read(SHARED).contains("login-mail")
						? project.report(TRADING_CLASS, "alim error " + missing("login-email")) : project.report(TRADING_CLASS, "alim");
		llm.calls(match("login-email", "login-mail"));
		String report = repair();
		assertEquals(project.read(SHARED).replace("login-email", "login-mail"), project.read("cikti/" + SHARED));
		assertTrue(report.contains("bu dosyanın kendi testi çalıştırılmadı, kimliği kullanan öbür dosyalar 3 kez geçti"), report);
		assertFalse(Files.exists(folder.resolve("cikti/" + TRADING)));
	}

	@Test
	@DisplayName("NFR-CI-10 silinen eleman kod bozulmuş sayılır, teste dokunulmaz")
	void deletedElementIsBrokenCode() throws Exception {
		changePage(OLD_PAGE.replace("<Button data-testid=\"order-submit\">\n", ""));
		passesWith("yok");
		llm.says("Emir düğmesi silinmiş.");
		String report = repair();
		assertFalse(Files.exists(folder.resolve("cikti/src")));
		// Kimliğin silindiği kesin, test tekrarlanmaz.
		assertTrue(project.commands.stream().noneMatch(command -> command.startsWith("surefire")), project.commands.toString());
		assertTrue(report.contains("🔴 Kod bozulmuş | TradingE2ETest: alim"), report);
		assertTrue(report.contains("order-submit kimliği bu değişiklikte silinmiş, aynı yere yenisi konmamış"), report);
		assertTrue(lastQuestion().contains("-<Button data-testid="), lastQuestion());
	}

	@Test
	@DisplayName("NFR-CI-10 LLM'in Java'nın bulmadığı bir kimlik önermesi kabul edilmez")
	void rejectsUnknownTestId() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-send"));
		passesWith("order-send");
		llm.calls(match("order-submit", "order-total")).calls(match("order-submit", "order-send"));
		repair();
		assertTrue(lastQuestion().contains("order-submit için sadece şunlardan biri yazılabilir: order-send"), lastQuestion());
		assertTrue(Files.exists(folder.resolve("cikti/" + TRADING)));
	}

	@Test
	@DisplayName("NFR-CI-10 LLM eleman silinmiş derse onarım önerilmez, kod şüpheli sayılır")
	void acceptsNoMatch() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-help"));
		passesWith("order-help");
		llm.calls(ScriptedLlm.call("no_match", Map.of("reason", "Emir düğmesi yerine yardım düğmesi konmuş."))).says("Düğme silinmiş.");
		String report = repair();
		assertFalse(Files.exists(folder.resolve("cikti/src")));
		assertTrue(report.contains("eleman silinmiş, adı değişmemiş: Emir düğmesi yerine yardım düğmesi konmuş."), report);
		assertTrue(output.toString(StandardCharsets.UTF_8).contains("kod bozulmuş olabilir"));
	}

	@Test
	@DisplayName("NFR-CI-10 kimlik düzelince başka beklentisi kırılan test önerilmez")
	void findsBugBehindRenamedTestId() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-send"));
		project.report(TRADING_CLASS, "alim error " + missing("order-submit"));
		project.answer = command -> !command.startsWith("surefire") || project.report(AUTH_CLASS, "giris") == null ? FakeProject.OK
				: project.report(TRADING_CLASS, "alim error to have text &quot;98.998&quot;. Current text: &quot;98.996&quot;");
		llm.calls(match("order-submit", "order-send")).says("Komisyon iki kat.");
		String report = repair();
		assertFalse(Files.exists(folder.resolve("cikti/src")));
		assertTrue(report.contains("Kimlik düzeldi ama test kırılıyor, kod bozulmuş olabilir."), report);
		assertTrue(report.contains("Komisyon iki kat."), report);
	}

	@Test
	@DisplayName("NFR-CI-10 gereksinimi değişen E2E testi ilk kırılan aşamayla birlikte onarılır")
	void repairsLaterStages() throws Exception {
		changePage(OLD_PAGE);
		project.write("docs/requirements.md", project.read("docs/requirements.md").replace("| Alım | — | Komisyon binde 1", "| Alım | — | Komisyon binde 2"));
		project.report(CLASS, "buys failure 97996 geldi", "sells");
		project.answer = command -> {
			if (command.startsWith("-Pmutasyon")) {
				return project.mutations("buys");
			}
			if (!command.startsWith("surefire")) {
				return FakeProject.OK;
			}
			boolean isUnit = project.read(FakeProject.TEST).contains("97996");
			boolean isPage = project.read(TRADING).contains("\"97.996\"") && !project.read(TRADING).contains("assertNotEquals");
			Result unit = command.contains(CLASS) ? project.report(CLASS, isUnit ? "buys" : "buys failure x", "sells") : FakeProject.OK;
			Result page = command.contains(TRADING_CLASS) ? project.report(TRADING_CLASS, isPage ? "alim" : "alim failure y") : FakeProject.OK;
			return unit.exitCode() + page.exitCode() == 0 ? FakeProject.OK : FakeProject.FAILED;
		};
		llm.calls(edit("98998", "97996")).calls(edit("98.998", "97.996"));
		String report = repair();
		assertTrue(isRepaired());
		assertTrue(project.read("cikti/" + TRADING).contains("97.996"));
		// Beklenen değer temel sınıftaki bir sabitten geliyor olabilir.
		assertTrue(lastQuestion().contains("testin temel sınıfları") && lastQuestion().contains("abstract class E2ETest"), lastQuestion());
		assertTrue(report.contains("2 gereksinim değişmiş"), report);
		// FR-AUTH-01 değişmedi, onun testi denenmez.
		assertTrue(project.commands.stream().noneMatch(command -> command.contains(AUTH_CLASS)), project.commands.toString());
	}

	@Test
	@DisplayName("NFR-CI-10 sayfalar derlenmemişse E2E testi bozuk sayılmaz, ajan durur")
	void needsPages() throws Exception {
		changePage(OLD_PAGE.replace("order-submit", "order-send"));
		passesWith("order-send");
		Files.delete(folder.resolve("target/classes/static/index.html"));
		String message = assertThrows(AgentException.class, this::repair).getMessage();
		assertTrue(message.contains("Sayfalar derlenmemiş"), message);
	}

	@Test
	@DisplayName("NFR-CI-10 derlenmeyen E2E testi sayfalar yokken onarılmaz, nedeni raporda yazar")
	void needsPagesToRepairNotCompiled() throws Exception {
		changePage(OLD_PAGE);
		Files.delete(folder.resolve("target/classes/static/index.html"));
		project.answer = command -> FakeProject.compileError(TRADING, 8, RENAMED);
		String report = repair();
		assertTrue(report.contains("TradingE2ETest: sayfalar derlenmemiş, E2E testi sınanamaz"), report);
		assertEquals(0, llm.questions().size());
	}
}
