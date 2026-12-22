// P-5.9 – Kontrol karakteri kuralı testleri
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoRegisterIU;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

// PostgreSQL metin alanına 0 kodlu karakteri (NUL) kabul etmez. Kural olmasaydı istek veritabanında patlar, 500 dönerdi.
class ControlCharacterTest {

	private static final char NUL = 0;
	private static final String AD_GECERSIZ = "Görünen ad geçersiz karakter içeriyor";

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
	@DisplayName("FR-AUTH-04 / FR-AUTH-13 görünen adda NUL karakteri veya satır sonu reddedilir")
	void addaKontrolKarakteri() {
		for (String ad : List.of("Ali" + NUL + "Can", "Ali\nCan")) {
			assertThat(hatalar(kayit(ad))).containsExactly(AD_GECERSIZ);
			assertThat(hatalar(new DtoProfileIU(ad))).containsExactly(AD_GECERSIZ);
		}
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "Ali Can", "Şükrü Çağrı Öğüt İpek", "Ali 🚀" })
	@DisplayName("FR-AUTH-04 / FR-AUTH-13 Türkçe harfli ve emojili ad kabul edilir")
	void siradanAd(String ad) {
		assertThat(hatalar(kayit(ad))).isEmpty();
		assertThat(hatalar(new DtoProfileIU(ad))).isEmpty();
	}

	@Test
	@DisplayName("FR-AUTH-06 e-postasında NUL karakteri olan giriş isteği reddedilir")
	void giristeKontrolKarakteri() {
		assertThat(hatalar(new DtoLoginIU("a" + NUL + "b@x.com", "dogru-sifre")))
				.containsExactly("E-posta geçersiz karakter içeriyor");
	}

	private static DtoRegisterIU kayit(String ad) {
		return new DtoRegisterIU("ali@x.com", "dogru-sifre", ad);
	}

	private static List<String> hatalar(Object istek) {
		return validator.validate(istek).stream().map(hata -> hata.getMessage()).toList();
	}
}
