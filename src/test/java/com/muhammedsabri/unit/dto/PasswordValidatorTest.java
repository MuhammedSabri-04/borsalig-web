// P-5.9 – Şifre kuralı testleri
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoRegisterIU;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

// Validator gerçek: kuralın kendisi kadar, @ValidPassword'ün DTO alanına bağlı olduğu da denenir.
class PasswordValidatorTest {

	private static final String COK_KISA = "Şifre en az 8 karakter olmalı";
	private static final String COK_UZUN = "Şifre çok uzun (en fazla 72 bayt)";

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

	static Stream<Arguments> gecerliSifreler() {
		return Stream.of(
				Arguments.of("8 karakter", "a".repeat(8)),
				Arguments.of("72 ASCII karakter = 72 bayt", "a".repeat(72)),
				Arguments.of("36 Türkçe harf = 72 bayt", "ş".repeat(36)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("gecerliSifreler")
	@DisplayName("FR-AUTH-04 kurala uyan şifre kabul edilir")
	void gecerliSifre(String aciklama, String sifre) {
		assertThat(kayitHatalari(sifre)).isEmpty();
	}

	static Stream<Arguments> gecersizSifreler() {
		return Stream.of(
				Arguments.of("yok (null)", null, COK_KISA),
				Arguments.of("boş", "", COK_KISA),
				Arguments.of("7 karakter", "a".repeat(7), COK_KISA),
				Arguments.of("73 ASCII karakter = 73 bayt", "a".repeat(73), COK_UZUN),
				Arguments.of("37 Türkçe harf = 74 bayt", "ş".repeat(37), COK_UZUN));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("gecersizSifreler")
	@DisplayName("FR-AUTH-04 kurala uymayan şifre nedenini söyleyen tek mesajla reddedilir")
	void gecersizSifre(String aciklama, String sifre, String beklenenMesaj) {
		assertThat(kayitHatalari(sifre)).containsExactly("password: " + beklenenMesaj);
	}

	@Test
	@DisplayName("FR-AUTH-14 yeni şifre aynı kurala uyar, eski şifrede uzunluk kuralı yoktur")
	void sifreDegistirme() {
		assertThat(hatalar(new DtoPasswordIU("kisa", "a".repeat(8)))).isEmpty();
		assertThat(hatalar(new DtoPasswordIU("kisa", "a".repeat(7)))).containsExactly("newPassword: " + COK_KISA);
	}

	@Test
	@DisplayName("FR-AUTH-06 girişte uzunluk kuralı yoktur: kısa şifre 400 değil 401 almalı")
	void giristeUzunlukKuraliYok() {
		assertThat(hatalar(new DtoLoginIU("ali@x.com", "kisa"))).isEmpty();
	}

	private static List<String> kayitHatalari(String sifre) {
		return hatalar(new DtoRegisterIU("ali@x.com", sifre, "Ali"));
	}

	private static List<String> hatalar(Object dto) {
		return validator.validate(dto).stream()
				.map(hata -> hata.getPropertyPath() + ": " + hata.getMessage())
				.toList();
	}
}
