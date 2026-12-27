// P-13.9 – "Beklenen değeri bilerek yanlış yap" adımının testleri
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WrongValuesTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			r.andExpect(status().isOk());                          | r.andExpect(status().is(418));
			r.andExpect(status().is(409));                         | r.andExpect(status().is(418));
			r.andExpect(MockMvcResultMatchers.status().isOk());    | r.andExpect(MockMvcResultMatchers.status().is(418));
			r.andExpect(jsonPath("$.a").value(5));                 | r.andExpect(jsonPath("$.a").value("ajanın bilerek yanlış yazdığı değer"));
			r.andExpect(content().string("x"));                    | r.andExpect(content().string("ajanın bilerek yanlış yazdığı değer"));
			r.andExpect(jsonPath("$.a").doesNotExist());           | r.andExpect(jsonPath("$.a").exists());
			r.andExpect(jsonPath("$.a").isNumber());               | r.andExpect(jsonPath("$.a").doesNotExist());
			r.andExpect(jsonPath("$.a", hasSize(2)));              | r.andExpect(jsonPath("$.a", org.hamcrest.Matchers.not(hasSize(2))));
			assertThat(cash).isEqualByComparingTo("5");            | assertThat(cash).isNotEqualByComparingTo("5");
			assertThat(rows).as("ad").hasSize(n);                  | assertThat(rows).as("ad").hasSize((n) + 1);
			Assertions.assertThat(a.b()).isNull();                 | Assertions.assertThat(a.b()).isNotNull();
			assertThat(optional).contains(42L);                    | assertThat(optional).isEqualTo("ajanın bilerek yanlış yazdığı değer");
			waitForText("order-status", "Bekliyor");               | waitForText("order-status", "ajanın bilerek yanlış yazdığı değer");
			waitForPage("/giris");                                 | waitForPage("/ajanin-yanlis-yazdigi-deger");
			find("login-email");                                   | find("/ajanin-yanlis-yazdigi-deger");
			assertThat(names).containsExactly("a", "b");           | assertThat(names).isEqualTo("ajanın bilerek yanlış yazdığı değer");
			""")
	@DisplayName("NFR-CI-09 her denetim türünün beklediği değer yanlış yapılır")
	void changesExpectation(String check, String wrong) {
		WrongValues wrongValues = WrongValues.of(test(check));
		assertEquals(1, wrongValues.checks().size(), wrongValues.checks().toString());
		assertTrue(wrongValues.code().contains(wrong), wrongValues.code());
		assertTrue(wrongValues.code().contains("void aYanlis1("), wrongValues.code());
		assertEquals(List.of(), wrongValues.unchecked());
	}

	@Test
	@DisplayName("NFR-CI-09 her kopyada sadece bir denetim değişir, testin kendisi çıkarılır, yardımcı metotlar kalır")
	void changesOneAtATime() {
		WrongValues wrongValues = WrongValues.of("""
				class ATest {
					@Test void a() { r.andExpect(status().isOk()); assertThat(x).isEqualTo(1); }
					private void helper() { r.andExpect(status().isOk()); }
				}
				""");
		assertEquals(List.of("aYanlis1", "aYanlis2"), List.copyOf(wrongValues.checks().keySet()));
		String code = wrongValues.code().replaceAll("\\s+", " ");
		assertTrue(code.contains("status().is(418)); assertThat(x).isEqualTo(1);"), code);
		assertTrue(code.contains("status().isOk()); assertThat(x).isNotEqualTo(1);"), code);
		assertTrue(code.contains("void helper() { r.andExpect(status().isOk()); }"), code);
		assertFalse(code.contains("void a()"), code);
		assertEquals(List.of("aTekrar2", "aTekrar3"), wrongValues.repeats());
		assertTrue(code.contains("void aTekrar3() { r.andExpect(status().isOk()); assertThat(x).isEqualTo(1); }"), code);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			assertThat(true).isTrue();
			assertThat("a").isEqualTo("a");
			mockMvc.perform(get("/x"));
			emir.status().name();
			""")
	@DisplayName("NFR-CI-09 sabit değeri denetleyen ya da hiç denetlemeyen test denetimsiz sayılır")
	void findsUncheckedTest(String statement) {
		assertEquals(List.of("a"), WrongValues.of(test(statement)).unchecked());
	}

	// isNull() ve isEmpty() zinciri bitirir, ortaya konursa kopya derlenmez.
	@Test
	@DisplayName("NFR-CI-09 zincirin ortasındaki isNotNull değiştirilmez, sonundaki denetim yeter")
	void keepsChainCompilable() {
		WrongValues wrongValues = WrongValues.of(test("assertThat(x).isNotNull().isEqualTo(1);"));
		assertEquals(List.of("assertThat(x).isNotNull().isEqualTo(1)"), List.copyOf(wrongValues.checks().values()));
	}

	@Test
	@DisplayName("NFR-CI-09 üretilen kopyada int, Türkçe bilgisayarda da int kalır")
	void keepsPrimitiveTypes() {
		String code = WrongValues.of(test("int quantity = 3; assertThat(quantity).isEqualTo(3);")).code();
		assertTrue(code.contains("int quantity = 3;"), code);
	}

	private static String test(String statement) {
		return "class ATest { @Test void a() { " + statement + " } }";
	}
}
