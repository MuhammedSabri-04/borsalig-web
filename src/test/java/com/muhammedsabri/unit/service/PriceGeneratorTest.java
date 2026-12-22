// P-6.7 – Simülatörün fiyat adımı
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.muhammedsabri.service.PriceGenerator;

class PriceGeneratorTest {

	private static final BigDecimal START = new BigDecimal("310.0000");

	@Test
	@DisplayName("FR-SIM-02 10.000 adımın hiçbiri %2'yi aşmaz ve fiyat gerçekten değişir")
	void adimSiniri() {
		PriceGenerator generator = new PriceGenerator(new Random(42));
		BigDecimal eski = START;
		int degisen = 0;

		for (int adim = 1; adim <= 10_000; adim++) {
			BigDecimal yeni = generator.next(eski);
			BigDecimal degisim = yeni.subtract(eski).abs();
			assertThat(degisim).as("adım %d: %s → %s", adim, eski, yeni)
					.isLessThanOrEqualTo(eski.multiply(new BigDecimal("0.02")));
			if (degisim.signum() != 0) {
				degisen++;
			}
			eski = yeni;
		}

		assertThat(degisen).isGreaterThan(9_000);
	}

	// Son iki satır: 0,0040'ın %2'si 0,00008'dir. HALF_UP bunu 0,0001 yapar ve fiyat %2,5 oynardı.
	@ParameterizedTest(name = "{1} → {2}")
	@CsvSource({ "100, 100.0000, 102.0000", "-100, 100.0000, 98.0000", "100, 0.0040, 0.0040", "-100, 0.0040, 0.0040" })
	@DisplayName("FR-SIM-02 en uç rastgele değerde bile değişim ±%2'de kırpılır ve sıfıra doğru yuvarlanır")
	void ucDegerler(double gaussian, BigDecimal eski, BigDecimal beklenen) {
		assertThat(new PriceGenerator(always(gaussian)).next(eski)).isEqualByComparingTo(beklenen);
	}

	@Test
	@DisplayName("FR-SIM-03 fiyat 0,0001'den art arda 100 en kötü adımda da aşağı inmez")
	void altSinir() {
		PriceGenerator generator = new PriceGenerator(always(-100));
		BigDecimal fiyat = new BigDecimal("0.0001");

		for (int adim = 0; adim < 100; adim++) {
			fiyat = generator.next(fiyat);
		}

		assertThat(fiyat).isEqualByComparingTo("0.0001");
	}

	@Test
	@DisplayName("FR-SIM-04 aynı seed 100 adımda aynı fiyat dizisini, farklı seed farklı diziyi verir")
	void ayniSeedAyniDizi() {
		assertThat(prices(42)).hasSize(100).isEqualTo(prices(42)).isNotEqualTo(prices(43));
	}

	private static List<BigDecimal> prices(long seed) {
		PriceGenerator generator = new PriceGenerator(new Random(seed));
		return Stream.iterate(START, generator::next).skip(1).limit(100).toList();
	}

	private static Random always(double gaussian) {
		return new Random() {
			@Override
			public double nextGaussian() {
				return gaussian;
			}
		};
	}
}
