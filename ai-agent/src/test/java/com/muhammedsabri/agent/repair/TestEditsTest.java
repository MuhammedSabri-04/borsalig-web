// P-13.11 – Testin bu değişiklikte düzenlenip düzenlenmediğinin testleri, gerçek git ile
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.analysis.TestCase;

class TestEditsTest {

	private static final String BASE = "src/test/java/com/muhammedsabri/support/ServiceTest.java";
	private static final String CODE = """
			package com.muhammedsabri.unit.service;

			import com.muhammedsabri.support.ServiceTest;

			class OrderServiceImplTest extends ServiceTest {

				private static final String CASH = "98998";

				@BeforeEach
				void price() {
					given(100);
				}

				@Test
				@DisplayName("FR-TRD-01 alım")
				void buys() {
					// komisyon binde 1
					check(7L);
				}

				@Test
				@DisplayName("FR-TRD-02 satım")
				void sells() {
					assertEquals("101", sell(7L));
				}

				private void check(long id) {
					assertEquals(CASH, buy(id));
				}
			}
			""";

	@TempDir
	private Path folder;
	private FakeProject project;
	private String baseSha;

	@BeforeEach
	void createProject() throws Exception {
		project = new FakeProject(folder);
		project.write(FakeProject.TEST, CODE);
		project.write(BASE, """
				package com.muhammedsabri.support;

				public abstract class ServiceTest {

					@BeforeEach
					void balance() {
						deposit(100_000);
					}
				}
				""");
		project.git("init", "-q");
		baseSha = project.commit();
	}

	private String edits(String method) {
		return new TestEdits(project.root, baseSha).of(new TestCase(project.root.resolve(FakeProject.TEST), "OrderServiceImplTest", method, "", Set.of(), ""));
	}

	private String after(String old, String now) throws Exception {
		return after(FakeProject.TEST, old, now);
	}

	private String after(String file, String old, String now) throws Exception {
		String code = project.read(file);
		project.write(file, code.replace(old, now));
		project.commit();
		String edits = edits("buys");
		project.write(file, code);
		return edits;
	}

	@Test
	@DisplayName("NFR-CI-10 testin, alanının, yardımcı ve hazırlık metodunun değişen satırları bulunur")
	void findsWhatTheTestUses() throws Exception {
		assertEquals("- check(7L);\n+ check(8L);\n", after("check(7L)", "check(8L)"));
		assertEquals("- private static final String CASH = \"98998\";\n+ private static final String CASH = \"98999\";\n", after("98998", "98999"));
		assertEquals("- assertEquals(CASH, buy(id));\n+ assertEquals(CASH, sell(id));\n", after("buy(id)", "sell(id)"));
		assertEquals("- given(100);\n+ given(200);\n", after("given(100)", "given(200)"));
		assertEquals("- deposit(100_000);\n+ deposit(10);\n", after(BASE, "100_000", "10"));
		assertEquals("- @BeforeEach\n- void price() {\n- given(100);\n- }\n", after("""
					@BeforeEach
					void price() {
						given(100);
					}
				""".indent(0), ""));
	}

	@Test
	@DisplayName("NFR-CI-10 başka testin değişmesi, yorum, boşluk ve görünen ad sayılmaz")
	void ignoresTheRest() throws Exception {
		assertEquals("", edits("buys"));
		assertEquals("", after("\"101\"", "\"102\""));
		assertEquals("", after("// komisyon binde 1", "// komisyon"));
		assertEquals("", after("check(7L);", "check( 7L );"));
		assertEquals("", after("FR-TRD-01 alım", "FR-TRD-01 alım yapılır"));
		assertEquals("", after("\n", "\r\n"));
	}

	@Test
	@DisplayName("NFR-CI-10 yeni eklenen test de değişmiş sayılır, eski commit bilinmiyorsa hiçbiri sayılmaz")
	void findsNewTest() throws Exception {
		project.write(FakeProject.TEST, CODE.replace("void buys()", "void eski()"));
		baseSha = project.commit();
		project.write(FakeProject.TEST, CODE);
		project.commit();
		assertEquals("+ @Test\n+ @DisplayName(\"FR-TRD-01 alım\")\n+ void buys() {\n+ // komisyon binde 1\n+ check(7L);\n+ }\n", edits("buys"));
		baseSha = "";
		assertEquals("", edits("buys"));
	}
}
