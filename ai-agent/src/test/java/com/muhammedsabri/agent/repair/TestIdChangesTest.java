// P-13.12 – Adı değişen data-testid'yi bulma testleri
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TestIdChangesTest {

	private static final String FORM = """
			<Button data-testid={`${testid}-cancel`}>
			<Button data-testid={`${testid}-submit`}>
			""";

	// before ve after aynı yerdeki satırlardır. rest: değişmeyen kod.
	private static TestIdChanges change(String before, String after, String rest) {
		return TestIdChanges.of("diff --git a/x.jsx b/x.jsx\n--- a/x.jsx\n+++ b/x.jsx\n@@ -5 +5 @@\n" + lines("-", before) + lines("+", after),
				after, rest);
	}

	private static String lines(String sign, String text) {
		return text.isEmpty() ? "" : text.replaceAll("(?m)^", sign) + "\n";
	}

	@Test
	@DisplayName("NFR-CI-10 birebir yazan kimliğin adı aynı yerde değiştiyse yeni adı bulunur")
	void findsRenamedId() {
		TestIdChanges ids = change("<Button data-testid=\"order-submit\">", "<Button data-testid=\"order-send\">", "");
		assertEquals(List.of("order-send"), ids.candidates("order-submit"));
		assertEquals("order-submit kimliği arayüzde artık yok, aynı yere eklenen: order-send", ids.describe("order-submit"));
	}

	@Test
	@DisplayName("NFR-CI-10 Form'a verilen kimlikten türeyen kimlikler de bulunur")
	void findsDerivedId() {
		TestIdChanges ids = change("<Form form={form} testid=\"alert\">", "<Form form={form} testid=\"price-alert\">", FORM);
		assertEquals(List.of("price-alert-submit"), ids.candidates("alert-submit"));
		assertEquals(List.of("price-alert"), ids.candidates("alert"));
		// Bu ek ortak bileşenlerde yok, kimlik başka bir yerden geliyordur.
		assertEquals(List.of(), ids.candidates("alert-list"));
	}

	@Test
	@DisplayName("NFR-CI-10 şablonla yazılan kimliğin sabit kısmı değiştiyse değeri korunur")
	void findsTemplate() {
		TestIdChanges ids = change("rowTestid={({ id }) => `order-row-${id}`}", "rowTestid={({ id }) => `order-line-${id}`}", "");
		assertEquals(List.of("order-line-17"), ids.candidates("order-row-17"));
		assertEquals(List.of("order-line-"), ids.candidates("order-row-"));
		assertEquals(List.of(), change("testid: `a-${id}`", "testid: `b-${id}-${no}`", "").candidates("a-1"));
	}

	@Test
	@DisplayName("NFR-CI-10 menüdeki adı değişen kimlik bulunur, satırın başka yeri de değiştiyse bulunmaz")
	void findsMenuName() {
		String link = "<NavLink data-testid={`nav-${item.name}`}>";
		String menu = "{ name: 'markets', to: '/piyasalar', icon: 'markets' },";
		assertEquals(List.of("nav-stocks"), change(menu, menu.replace("name: 'markets'", "name: 'stocks'"), link).candidates("nav-markets"));
		assertEquals(List.of(), change(menu, "{ name: 'stocks', to: '/hisseler', icon: 'markets' },", link).candidates("nav-markets"));
		assertEquals(List.of(), change(menu, "", link).candidates("nav-markets"));
	}

	@Test
	@DisplayName("NFR-CI-10 silinen elemanın adı değişmiş sayılmaz")
	void deletedIsNotRenamed() {
		TestIdChanges ids = change("<Button data-testid=\"order-submit\">", "", "");
		assertEquals(List.of(), ids.candidates("order-submit"));
		assertTrue(ids.isDeleted("order-submit"));
		assertEquals("order-submit kimliği bu değişiklikte silinmiş, aynı yere yenisi konmamış", ids.describe("order-submit"));
	}

	@Test
	@DisplayName("NFR-CI-10 yeni kimlik başka yerdeyse, önceden varsa ya da eskisi hâlâ duruyorsa ad değişikliği sayılmaz")
	void needsProof() {
		String before = "<Button data-testid=\"order-submit\">";
		String after = "<Button data-testid=\"order-send\">";
		assertEquals(List.of(), TestIdChanges.of("diff --git a/x.jsx b/x.jsx\n@@ -5 +4,0 @@\n-" + before + "\n@@ -90,0 +90 @@\n+" + after + "\n", after)
				.candidates("order-submit"));
		assertEquals(List.of(), change(before, after, after).candidates("order-submit"));
		assertEquals(List.of(), change(before, after, before).candidates("order-submit"));
		assertFalse(change(before, after, "").isDeleted("order-submit"));
		assertFalse(change(before, "", before).isDeleted("order-submit"));
		assertFalse(change(before, "", "").isDeleted("login-submit"));
		assertTrue(change(before, after, before).describe("order-submit").contains("arayüzün kodunda duruyor"));
		assertTrue(change(before, after, "").describe("login-submit").contains("arayüzün kodunda bulunamadı"));
	}

	@Test
	@DisplayName("NFR-CI-10 iki seçenekli satırda adaylar birlikte döner, birbirine benzeyen şablonlardan en uzunu seçilir")
	void returnsAllCandidates() {
		assertEquals(List.of("user-open", "user-close"), change("data-testid={on ? 'user-a' : 'user-b'}", "data-testid={on ? 'user-open' : 'user-close'}", "")
				.candidates("user-a"));
		TestIdChanges ids = change("rowTestid={(x) => `admin-instrument-row-${x}`}", "rowTestid={(x) => `admin-row-${x}`}", "data-testid={`admin-instrument-${x}`}");
		assertEquals(List.of("admin-row-GARAN"), ids.candidates("admin-instrument-row-GARAN"));
		assertEquals(List.of(), ids.candidates("admin-instrument-GARAN"));
	}

	@Test
	@DisplayName("NFR-CI-10 test kodunda sadece adı değişmiş kimlikler seçilir")
	void findsIdsInTestCode() {
		TestIdChanges ids = change("data-testid=\"order-submit\"", "data-testid=\"order-send\"", "data-testid=\"order-total\"");
		assertEquals(Map.of("order-submit", List.of("order-send")),
				ids.renamedIn("click(\"order-submit\"); assertEquals(\"order submit\", text(\"order-total\"));"));
	}
}
