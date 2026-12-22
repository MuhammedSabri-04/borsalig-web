// P-6.7 – Faz 5 isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentUpdateIU;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPriceQueryIU;
import com.muhammedsabri.dto.DtoSectorIU;
import com.muhammedsabri.dto.DtoTestPriceIU;
import com.muhammedsabri.dto.MarketEventTarget;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class MarketDtoValidationTest {

	private static final char NUL = 0;

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void validatorKur() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void validatorKapat() {
		factory.close();
	}

	@Test
	@DisplayName("NFR-API-04 sayfa parametreleri verilmezse page 0, size 20 olur")
	void sayfaVarsayilanlari() {
		DtoPageIU istek = new DtoPageIU(null, null);

		assertThat(istek.page()).isZero();
		assertThat(istek.size()).isEqualTo(20);
		assertThat(hataliAlanlar(istek)).isEmpty();
	}

	@Test
	@DisplayName("NFR-API-04 page 0 ile 1000000, size 1 ile 100 arasındadır, sınırlar dahil")
	void sayfaSinirlari() {
		assertThat(hataliAlanlar(new DtoPageIU(0, 1))).isEmpty();
		assertThat(hataliAlanlar(new DtoPageIU(1_000_000, 100))).isEmpty();

		assertThat(hataliAlanlar(new DtoPageIU(-1, 20))).containsExactly("page");
		assertThat(hataliAlanlar(new DtoPageIU(1_000_001, 20))).containsExactly("page");
		assertThat(hataliAlanlar(new DtoPageIU(0, 0))).containsExactly("size");
		assertThat(hataliAlanlar(new DtoPageIU(0, 101))).containsExactly("size");
	}

	@Test
	@DisplayName("FR-MKT-06 komisyon oranı 0 ile 0,05 arasındadır, sınırlar dahil")
	void komisyonSinirlari() {
		assertThat(hataliAlanlar(piyasa("BIST", "Ad", "0"))).isEmpty();
		assertThat(hataliAlanlar(piyasa("BIST", "Ad", "0.05"))).isEmpty();

		assertThat(hataliAlanlar(piyasa("BIST", "Ad", "-0.0001"))).containsExactly("commissionRate");
		assertThat(hataliAlanlar(piyasa("BIST", "Ad", "0.0501"))).containsExactly("commissionRate");
		// 5 ondalık hane: kolon 4 hane tutar, kural olmasa veritabanı sessizce yuvarlardı.
		assertThat(hataliAlanlar(piyasa("BIST", "Ad", "0.00125"))).containsExactly("commissionRate");
	}

	@Test
	@DisplayName("FR-MKT-06 piyasa kodu 2-10 büyük harf veya rakamdır")
	void piyasaKodu() {
		assertThat(hataliAlanlar(piyasa("FX", "Ad", "0"))).isEmpty();
		assertThat(hataliAlanlar(piyasa("ABCDEFGH10", "Ad", "0"))).isEmpty();

		for (String kod : List.of("bist", "B", "ABCDEFGH101", "BİST", "BI ST", "")) {
			assertThat(hataliAlanlar(piyasa(kod, "Ad", "0"))).as(kod).containsExactly("code");
		}
	}

	@Test
	@DisplayName("FR-MKT-06 / FR-MKT-09 / FR-MKT-10 piyasa, sektör ve varlık adı boş, çok uzun veya kontrol karakterli olamaz")
	void adlar() {
		assertThat(hataliAlanlar(piyasa("BIST", "ş".repeat(100), "0"))).isEmpty();
		assertThat(hataliAlanlar(new DtoSectorIU("ş".repeat(50)))).isEmpty();

		for (String ad : List.of(" ", "ş".repeat(101), "Borsa" + NUL)) {
			assertThat(hataliAlanlar(piyasa("BIST", ad, "0"))).containsExactly("name");
			assertThat(hataliAlanlar(varlik("THYAO", ad, "1"))).containsExactly("name");
			assertThat(hataliAlanlar(new DtoInstrumentUpdateIU(ad, 1L, true))).containsExactly("name");
		}
		for (String ad : List.of(" ", "ş".repeat(51), "Enerji" + NUL)) {
			assertThat(hataliAlanlar(new DtoSectorIU(ad))).containsExactly("name");
		}
	}

	@Test
	@DisplayName("FR-SIM-08 piyasa olayının yüzdesi -50 ile 50 arasındadır, sınırlar dahil; bütün alanlar zorunludur")
	void olayYuzdesi() {
		for (String yuzde : List.of("-50", "50", "-0.01", "12.5")) {
			assertThat(hataliAlanlar(olay(yuzde))).as(yuzde).isEmpty();
		}
		for (String yuzde : List.of("-50.01", "50.01", "1.005")) {
			assertThat(hataliAlanlar(olay(yuzde))).as(yuzde).containsExactly("percent");
		}
		assertThat(hataliAlanlar(new DtoMarketEventIU(null, null, null)))
				.containsExactlyInAnyOrder("targetType", "targetId", "percent");
	}

	@Test
	@DisplayName("FR-MKT-10 sembol 1-20 harf (A-Z) veya rakamdır, küçük harf de yazılabilir")
	void sembol() {
		for (String sembol : List.of("THYAO", "thyao", "X", "A".repeat(20))) {
			assertThat(hataliAlanlar(varlik(sembol, "Ad", "1"))).as(sembol).isEmpty();
		}
		for (String sembol : List.of("THY AO", "İSCTR", "A".repeat(21), "")) {
			assertThat(hataliAlanlar(varlik(sembol, "Ad", "1"))).as(sembol).containsExactly("symbol");
		}
	}

	@Test
	@DisplayName("FR-MKT-10 / NFR-TST-01 başlangıç fiyatı ve test fiyatı en az 0,0001, en fazla 10 tam ve 4 ondalık hanelidir")
	void baslangicFiyati() {
		for (String fiyat : List.of("0.0001", "310", "9999999999.9999")) {
			assertThat(hataliAlanlar(varlik("THYAO", "Ad", fiyat))).as(fiyat).isEmpty();
			assertThat(hataliAlanlar(new DtoTestPriceIU(new BigDecimal(fiyat)))).as(fiyat).isEmpty();
		}
		// 0.00001 iki kurala birden aykırıdır (alt sınır ve hane sayısı), bu yüzden alan adı iki kez gelir.
		for (String fiyat : List.of("0", "-1", "0.00001", "1.00001", "10000000000")) {
			assertThat(hataliAlanlar(varlik("THYAO", "Ad", fiyat))).as(fiyat).isNotEmpty()
					.containsOnly("initialPrice");
			assertThat(hataliAlanlar(new DtoTestPriceIU(new BigDecimal(fiyat)))).as(fiyat).isNotEmpty()
					.containsOnly("price");
		}
	}

	@Test
	@DisplayName("FR-MKT-05 limit 1 ile 1000 arasındadır, verilmezse 100 olur")
	void fiyatGecmisiSiniri() {
		assertThat(new DtoPriceQueryIU(null).limit()).isEqualTo(100);
		assertThat(hataliAlanlar(new DtoPriceQueryIU(1))).isEmpty();
		assertThat(hataliAlanlar(new DtoPriceQueryIU(1000))).isEmpty();

		assertThat(hataliAlanlar(new DtoPriceQueryIU(0))).containsExactly("limit");
		assertThat(hataliAlanlar(new DtoPriceQueryIU(1001))).containsExactly("limit");
	}

	private static DtoInstrumentCreateIU varlik(String sembol, String ad, String fiyat) {
		return new DtoInstrumentCreateIU(1L, 1L, sembol, ad, new BigDecimal(fiyat));
	}

	private static DtoMarketEventIU olay(String yuzde) {
		return new DtoMarketEventIU(MarketEventTarget.SECTOR, 1L, new BigDecimal(yuzde));
	}

	private static DtoMarketIU piyasa(String kod, String ad, String komisyon) {
		return new DtoMarketIU(kod, ad, "TRY", LocalTime.of(10, 0), LocalTime.of(18, 0), new BigDecimal(komisyon),
				false, true);
	}

	private static List<String> hataliAlanlar(Object istek) {
		return validator.validate(istek).stream().map(hata -> hata.getPropertyPath().toString()).toList();
	}
}
