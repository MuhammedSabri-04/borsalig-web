// P-13.11 – LLM'in değişikliğini dosyaya uygulamanın testleri
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EditTest {

	@Test
	@DisplayName("NFR-CI-10 metin geçtiği her yerde değişir, başka bir adın parçası değişmez")
	void replacesEverywhere() {
		assertEquals("a.price(1); a.price(2); a.requote(3);",
				Edit.apply("a.quote(1); a.quote(2); a.requote(3);", List.of(new Edit("quote(", "price("))).code());
		assertEquals("$1 \\x", Edit.apply("eski", List.of(new Edit("eski", "$1 \\x"))).code());
	}

	@Test
	@DisplayName("NFR-CI-10 girinti farkı metni bulmayı engellemez, dosyanın satır sonları korunur")
	void ignoresWhitespace() {
		assertEquals("\tx(1,\r\n\t2);\r\n", Edit.apply("\ta(1,\r\n\t\t\t2);\r\n", List.of(new Edit("  a(1,\n    2);", "x(1,\n\t2);"))).code());
	}

	@Test
	@DisplayName("NFR-CI-10 bulunamayan, boş ve etkisiz değişiklik LLM'e geri döner")
	void explainsProblem() {
		assertTrue(Edit.apply("a", List.of(new Edit("b", "c"))).problem().startsWith("Bu metin dosyada yok"));
		assertEquals("old boş olamaz", Edit.apply("a", List.of(new Edit(" ", "c"))).problem());
		assertEquals("Dosyada hiçbir şey değişmedi", Edit.apply("a", List.of()).problem());
	}
}
