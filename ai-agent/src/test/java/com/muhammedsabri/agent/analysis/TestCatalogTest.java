// P-13.5 – Test sınıflarını okumanın testleri
package com.muhammedsabri.agent.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;

class TestCatalogTest {

	@TempDir
	private Path dir;

	@Test
	@DisplayName("NFR-TST-07 test adlarındaki gereksinim numaraları okunur, yorumdaki test sayılmaz")
	void readsRulesFromDisplayNames() throws Exception {
		write("OrderTest.java", """
				class OrderTest {
					@Test
					@DisplayName("FR-TRD-01 / INV-01 yetersiz bakiye: " + "NFR-API-09 500 dönmez")
					void rejects() {
						String sql = \"\"\"
								FR-TRD-99
								\"\"\";
					}

					// @Test @DisplayName("FR-TRD-02 yorum satırı")
					@ParameterizedTest
					void withoutNumber(int value) {
					}

					private void helper() {
					}
				}
				""");
		TestCatalog catalog = TestCatalog.read(dir);
		assertEquals(2, catalog.tests().size());
		TestCase first = catalog.tests().getFirst();
		assertEquals("OrderTest#rejects", first.className() + "#" + first.method());
		assertEquals(Set.of("FR-TRD-01", "INV-01", "NFR-API-09"), first.rules());
		assertEquals(Set.of(), catalog.tests().getLast().rules());
		assertEquals(1, catalog.count("FR-TRD-01"));
		assertEquals(0, catalog.count("FR-TRD-02"));
		assertEquals(0, catalog.count("FR-TRD-99"));
	}

	@Test
	@DisplayName("NFR-TST-07 projenin bütün test dosyaları okunabiliyor")
	void readsRealTests() {
		TestCatalog catalog = TestCatalog.read(Path.of("../src/test/java"));
		assertTrue(catalog.tests().size() > 300, catalog.tests().size() + " test");
		assertTrue(catalog.count("FR-TRD-01") > 0);
	}

	@Test
	@DisplayName("NFR-CI-06 okunamayan klasör ve bozuk dosya sessizce atlanmaz")
	void failsOnUnreadableTests() throws Exception {
		assertThrows(AgentException.class, () -> TestCatalog.read(dir.resolve("yok")));
		write("Bozuk.java", "class Bozuk { void a( }");
		assertThrows(AgentException.class, () -> TestCatalog.read(dir));
	}

	private void write(String name, String code) throws IOException {
		Files.writeString(dir.resolve(name), code);
	}
}
