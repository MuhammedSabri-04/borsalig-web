// P-9.5 – Fiyatın Türkçe yazılışı
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.muhammedsabri.service.PriceText;

class PriceTextTest {

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource(delimiter = '|', textBlock = """
			1234.5000       | 1.234,50
			0.0001          | 0,0001
			110             | 110,00
			101.2050        | 101,205
			9999999999.9999 | 9.999.999.999,9999""")
	@DisplayName("NFR-API-07 fiyat binlik nokta, ondalık virgül ve en az 2 en fazla 4 ondalıkla yazılır")
	void bicim(BigDecimal price, String expected) {
		assertThat(PriceText.format(price)).isEqualTo(expected);
	}

	@Test
	@DisplayName("NFR-API-07 sunucunun dili İngilizce olsa da biçim değişmez")
	void sunucuDili() {
		Locale before = Locale.getDefault();
		Locale.setDefault(Locale.US);
		try {
			assertThat(PriceText.format(new BigDecimal("1234.5000"))).isEqualTo("1.234,50");
		} finally {
			Locale.setDefault(before);
		}
	}
}
