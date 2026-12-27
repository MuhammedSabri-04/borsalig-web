// P-13.9 – Kod denetiminin testleri
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.agent.explore.Requirements;

class CodeCheckTest {

	private static final Requirements REQUIREMENTS = Requirements.read(Path.of("../docs/requirements.md"));
	private static final CodeGap UNIT = new CodeGap("com.x.Sector", "save", List.of(), false);
	private static final RuleGap API = new RuleGap("FR-MKT-09", "Ad benzersizdir (409)", "");
	private static final String API_TEST = """
			package com.muhammedsabri.ai;

			import static org.hamcrest.Matchers.hasSize;
			import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
			import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
			import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
			import java.nio.charset.StandardCharsets;
			import org.junit.jupiter.api.DisplayName;
			import org.junit.jupiter.api.Test;
			import org.springframework.http.MediaType;
			import com.jayway.jsonpath.JsonPath;
			import com.muhammedsabri.support.TradingIntegrationTest;

			class ATest extends TradingIntegrationTest {
				@Test
				@DisplayName("FR-MKT-09 aynı ad 409")
				void sameName() throws Exception {
					mockMvc.perform(get("/api/v1/sectors")).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
				}
			}
			""";

	@Test
	@DisplayName("NFR-CI-09 projenin kurallarına uyan unit testi kabul edilir")
	void acceptsGoodTest() {
		CodeCheck check = CodeCheck.of("""
				package com.muhammedsabri.ai;

				import static org.assertj.core.api.Assertions.*;
				import static org.mockito.Mockito.when;

				import java.util.List;
				import org.junit.jupiter.api.DisplayName;
				import org.junit.jupiter.api.Test;
				import org.junit.jupiter.api.extension.ExtendWith;
				import org.junit.jupiter.params.ParameterizedTest;
				import org.junit.jupiter.params.provider.MethodSource;
				import org.junit.jupiter.params.provider.ValueSource;
				import org.mockito.Mock;
				import org.mockito.junit.jupiter.MockitoExtension;
				import org.springframework.data.domain.PageImpl;
				import com.muhammedsabri.repository.SectorRepository;

				@ExtendWith(MockitoExtension.class)
				class SectorServiceImplAiTest {
					@Mock
					private SectorRepository repository;

					@Test
					@DisplayName("FR-MKT-02 / INV-01 sektörler listelenir")
					void lists() {
						when(repository.findAll()).thenReturn(List.of());
						assertThat(new PageImpl<>(this.repository.findAll()).getContent()).isInstanceOf(List.class).isEmpty();
						assertThat(Integer.MAX_VALUE).isPositive();
					}

					@ParameterizedTest
					@ValueSource(strings = "a#b")
					@DisplayName("FR-MKT-09 ad")
					void names(String name) {
						assertThat(name).contains("#");
					}

					@ParameterizedTest
					@MethodSource("names")
					@DisplayName("FR-MKT-09 ad")
					void moreNames(String name) {
						assertThat(name).isNotNull();
					}
				}
				""", REQUIREMENTS, UNIT);
		assertEquals(List.of(), check.problems());
		assertEquals("SectorServiceImplAiTest", check.className());
	}

	@ParameterizedTest
	@DisplayName("NFR-SEC-02 / NFR-CI-09 izin listesinde olmayan import reddedilir")
	@ValueSource(strings = { "java.nio.file.Files", "java.io.File", "java.net.http.HttpClient", "java.lang.reflect.Method",
			"java.util.concurrent.Executors", "java.util.logging.FileHandler", "org.junit.jupiter.api.io.TempDir",
			"org.assertj.core.util.Files", "org.springframework.test.util.ReflectionTestUtils",
			"org.springframework.core.io.FileSystemResource", "com.muhammedsabrix.Fake" })
	void rejectsImport(String name) {
		assertEquals(List.of("Bu import'a izin yok: " + name), problems("import " + name + ";", ""));
	}

	@ParameterizedTest
	@DisplayName("NFR-SEC-02 izinli paketteki tehlikeli sınıf reddedilir")
	@CsvSource({ "java.util.Scanner, Scanner", "java.util.Formatter, Formatter", "java.util.ServiceLoader, ServiceLoader",
			"java.util.Timer, Timer", "org.junit.jupiter.params.provider.CsvFileSource, CsvFileSource" })
	void rejectsDangerousClassInAllowedPackage(String name, String simpleName) {
		assertEquals(List.of(simpleName + " kullanılamaz"), problems("import " + name + ";", ""));
	}

	@Test
	@DisplayName("NFR-SEC-02 / NFR-CI-09 toplu import reddedilir, içinden ne geldiği görülmezdi")
	void rejectsWildcardImport() {
		assertEquals(List.of("Toplu import kullanılamaz: java.util.*"), problems("import java.util.*;", ""));
	}

	@ParameterizedTest
	@DisplayName("NFR-SEC-02 import istemeyen yollar da kapalıdır")
	@CsvSource(delimiter = '|', value = {
			"System.getenv();                                              | System kullanılamaz",
			"var env = (java.util.function.Supplier<Object>) System::getenv; | System kullanılamaz",
			"Runtime.getRuntime();                                         | Runtime kullanılamaz",
			"new ProcessBuilder(\"env\");                                  | ProcessBuilder kullanılamaz",
			"ProcessHandle.current();                                      | ProcessHandle kullanılamaz",
			"Thread.sleep(10);                                             | Thread kullanılamaz",
			"Class<?> type = null;                                         | Class kullanılamaz",
			"java.nio.file.Files.readString(null);                         | Sınıf tam adıyla yazılamaz, import et: java.nio.file.Files",
			"new java.io.File(\"/proc/1/environ\");                        | Sınıf tam adıyla yazılamaz, import et: java.io.File",
			"Object o = java.io.File.class;                                | Sınıf tam adıyla yazılamaz, import et: java.io.File",
			"\"\".getClass();                                              | getClass() kullanılamaz",
			"String.class.getClassLoader();                                | getClassLoader() kullanılamaz",
			"String.class.getMethod(\"length\");                           | getMethod() kullanılamaz",
			"String.class.getResource(\"/application.yml\");               | getResource() kullanılamaz" })
	void rejectsCodeWithoutImport(String statement, String problem) {
		assertTrue(problems("", statement).contains(problem), problems("", statement).toString());
	}

	@Test
	@DisplayName("NFR-SEC-02 metot referansı ve tam adlı anotasyon da denetlenir")
	void rejectsReferenceAndQualifiedAnnotation() {
		assertEquals(List.of("getClass() kullanılamaz"), problems("import java.util.function.Function;",
				"Function<Object, Object> f = Object::getClass;"));
		assertEquals(List.of("Anotasyon tam adıyla yazılamaz, import et: java.lang.Deprecated"),
				problems("", "@java.lang.Deprecated int a = 1;"));
	}

	@Test
	@DisplayName("NFR-SEC-02 tip parametresindeki tam adlı sınıf da bulunur, her sınıf bir kez yazılır")
	void rejectsQualifiedTypeArgument() {
		assertEquals(List.of("Sınıf tam adıyla yazılamaz, import et: java.io.File"),
				problems("import java.util.List;", "List<java.io.File> files = null;"));
	}

	@Test
	@DisplayName("NFR-SEC-02 metinle gösterilen başka bir sınıfın metodu çağrılamaz")
	void rejectsForeignMethodSource() {
		String code = test("FR-MKT-09 a", "").replace("@Test",
				"@org.junit.jupiter.params.provider.MethodSource(\"java.lang.System#getenv\") @Test")
				.replace("@org.junit.jupiter.params.provider.MethodSource", "@MethodSource");
		assertEquals(List.of("@MethodSource sadece bu sınıftaki bir metodu gösterebilir"),
				CodeCheck.of(code, REQUIREMENTS, UNIT).problems());
	}

	@Test
	@DisplayName("NFR-SEC-02 \\u ile gizlenen kelime denetimden geçemez")
	void rejectsUnicodeEscape() {
		CodeCheck check = CodeCheck.of(test("FR-MKT-09 a", "\\" + "u0053ystem.getenv();"), REQUIREMENTS, UNIT);
		assertEquals(1, check.problems().size());
		assertTrue(check.problems().getFirst().startsWith("\\" + "u ile yazılan"), check.toString());
	}

	@Test
	@DisplayName("NFR-CI-09 / NFR-TST-07 numarasız test ve var olmayan numara reddedilir")
	void rejectsMissingOrUnknownRequirement() {
		assertEquals(List.of("adds testinin @DisplayName'inde gereksinim numarası yok"),
				CodeCheck.of(test("sektör eklenir", ""), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of("Böyle bir gereksinim yok: FR-MKT-99"),
				CodeCheck.of(test("FR-MKT-09 / FR-MKT-99 sektör eklenir", ""), REQUIREMENTS, UNIT).problems());
	}

	@Test
	@DisplayName("NFR-CI-09 yanlış paket, yanlış sınıf adı, ikinci sınıf, etiket ve testi olmayan sınıf reddedilir")
	void rejectsWrongShape() {
		String good = test("FR-MKT-09 a", "");
		String shape = "Dosyada adı Test ile biten tek bir sınıf olmalı";
		assertEquals(List.of("Paket com.muhammedsabri.ai olmalı"),
				CodeCheck.of(good.replace("sabri.ai;", "sabri.unit;"), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of(shape), CodeCheck.of(good.replace("class ATest", "class A"), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of(shape), CodeCheck.of(good.replace("class ATest", "class İTest"), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of(shape), CodeCheck.of(good + "class B { }", REQUIREMENTS, UNIT).problems());
		assertEquals(List.of("@Tag kullanılamaz: unit testi etiketsizdir, API testinin etiketi temel sınıfındadır"),
				CodeCheck.of(good.replace("@Test", "@Tag(\"integration\") @Test"), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of("Test metodu private veya static olamaz: adds"),
				CodeCheck.of(good.replace("void adds", "private void adds"), REQUIREMENTS, UNIT).problems());
		assertEquals(List.of("Sınıfta test metodu yok"), CodeCheck.of(good.replace("@Test", ""), REQUIREMENTS, UNIT).problems());
	}

	@Test
	@DisplayName("NFR-CI-09 okunamayan kodun hatası LLM'e geri verilebilir")
	void explainsBrokenCode() {
		CodeCheck check = CodeCheck.of("class ATest { void a( }", REQUIREMENTS, UNIT);
		assertEquals(1, check.problems().size());
		assertTrue(check.problems().getFirst().startsWith("Java kodu okunamadı: "), check.toString());
	}

	private static List<String> problems(String imports, String statement) {
		return CodeCheck.of(test("FR-MKT-09 a", statement).replace("class ATest", imports + "\nclass ATest"), REQUIREMENTS, UNIT)
				.problems();
	}

	private static String test(String displayName, String statement) {
		return "package com.muhammedsabri.ai;\nclass ATest {\n@Test @DisplayName(\"" + displayName + "\") void adds() { " + statement
				+ " }\n}\n";
	}

	@Test
	@DisplayName("NFR-CI-09 temel sınıftan türeyen API testi kabul edilir, aynı kod unit testi olarak edilmez")
	void acceptsApiTest() {
		assertEquals(List.of(), CodeCheck.of(API_TEST, REQUIREMENTS, API).problems());
		List<String> asUnit = CodeCheck.of(API_TEST, REQUIREMENTS, UNIT).problems();
		assertTrue(asUnit.contains("Unit testi başka bir sınıftan türeyemez"), asUnit.toString());
		assertTrue(asUnit.contains("Bu import'a izin yok: com.jayway.jsonpath.JsonPath"), asUnit.toString());
	}

	@Test
	@DisplayName("NFR-TST-01 / NFR-SEC-02 API testi veritabanını kendisi seçemez: temel sınıf zorunlu, sınıf anotasyonu yasak")
	void rejectsOwnContext() {
		String base = "API testi com.muhammedsabri.support.TradingIntegrationTest'ten türemeli";
		assertEquals(List.of(base), api("extends TradingIntegrationTest ", ""));
		assertEquals(List.of(base), api("extends TradingIntegrationTest ", "extends E2ETest "));
		// Aynı adlı başka bir sınıf.
		assertEquals(List.of(base), api("com.muhammedsabri.support.Trading", "com.muhammedsabri.ai.Trading"));
		assertTrue(api("class ATest", "@ActiveProfiles(\"local\") class ATest")
				.contains("API testinin sınıfına anotasyon yazılamaz, hepsi temel sınıftadır"));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			import org.springframework.beans.factory.annotation.Value;            | Bu import'a izin yok: org.springframework.beans.factory.annotation.Value
			import org.springframework.core.io.Resource;                          | Bu import'a izin yok: org.springframework.core.io.Resource
			import org.springframework.test.context.DynamicPropertySource;        | Bu import'a izin yok: org.springframework.test.context.DynamicPropertySource
			import com.muhammedsabri.starter.BorsaligWebApplication;              | Bu import'a izin yok: com.muhammedsabri.starter.BorsaligWebApplication
			import java.nio.file.Files;                                           | Bu import'a izin yok: java.nio.file.Files
			""")
	@DisplayName("NFR-SEC-02 API testi ortama ve dosyaya giden sınıfları import edemez")
	void rejectsApiImports(String line, String problem) {
		assertEquals(List.of(problem), api("import com.jayway.jsonpath.JsonPath;", line));
	}

	@Test
	@DisplayName("NFR-SEC-02 API testi MockMvc üzerinden uygulamanın context'ine ulaşamaz")
	void rejectsContext() {
		assertEquals(List.of("getResources() kullanılamaz", "getWebApplicationContext() kullanılamaz", "getDispatcherServlet() kullanılamaz"),
				api("mockMvc.perform", "mockMvc.getDispatcherServlet().getWebApplicationContext().getResources(\"file:/x\"); mockMvc.perform"));
	}

	@Test
	@DisplayName("NFR-TST-07 API testi kapattığı gereksinimin numarasını taşır")
	void rejectsOtherRequirement() {
		assertEquals(List.of("En az bir testin @DisplayName'i FR-MKT-09 ile başlamalı"), api("FR-MKT-09 aynı", "FR-MKT-02 aynı"));
	}

	private static List<String> api(String old, String replacement) {
		assertTrue(API_TEST.contains(old), old);
		return CodeCheck.of(API_TEST.replace(old, replacement), REQUIREMENTS, API).problems();
	}
}
