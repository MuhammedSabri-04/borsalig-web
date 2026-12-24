// P-9.5 – İzleme listesi ve fiyat alarmı isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.model.AlertCondition;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class WatchlistAlertDtoValidationTest {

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
	@DisplayName("FR-WCH-01 / FR-WCH-03 liste adı boşluklar atıldıktan sonra 1-50 karakter olmalı")
	void listeAdi() {
		assertThat(errors(new DtoWatchlistIU(" a "))).isEmpty();
		assertThat(errors(new DtoWatchlistIU(" " + "a".repeat(50) + " "))).isEmpty();
		assertThat(errors(new DtoWatchlistIU("a".repeat(51)))).containsExactly("Liste adı en fazla 50 karakter olabilir");
		assertThat(errors(new DtoWatchlistIU("   "))).containsExactly("Liste adı boş olamaz");
		assertThat(errors(new DtoWatchlistIU(null))).containsExactly("Liste adı boş olamaz");
		assertThat(errors(new DtoWatchlistIU("Lis\u0000te"))).containsExactly("Liste adı geçersiz karakter içeriyor");
	}

	@Test
	@DisplayName("FR-WCH-05 listeye eklenecek varlık boş olamaz")
	void listeyeEklenenVarlik() {
		assertThat(errors(new DtoWatchlistItemIU(1L))).isEmpty();
		assertThat(errors(new DtoWatchlistItemIU(null))).containsExactly("Varlık boş olamaz");
	}

	@ParameterizedTest
	@ValueSource(strings = { "0.0001", "110", "110.1234", "9999999999.9999" })
	@DisplayName("FR-ALR-01 hedef fiyat 0,0001 ile 10 tam ve 4 ondalık hane arasında kabul edilir")
	void gecerliHedef(String target) {
		assertThat(errors(alert(target))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1" })
	@DisplayName("FR-ALR-01 hedef fiyat 0 ve negatif olamaz")
	void kucukHedef(String target) {
		assertThat(errors(alert(target))).containsExactly("Hedef fiyat en az 0,0001 olabilir");
	}

	@ParameterizedTest
	@ValueSource(strings = { "110.12345", "10000000000" })
	@DisplayName("FR-ALR-01 hedef fiyat 5 ondalık veya 11 tam hane içeremez")
	void uzunHedef(String target) {
		assertThat(errors(alert(target))).containsExactly("Hedef fiyat en fazla 10 tam ve 4 ondalık haneli olabilir");
	}

	@Test
	@DisplayName("FR-ALR-01 varlık, koşul ve hedef fiyat boş olamaz")
	void bosAlarm() {
		assertThat(errors(new DtoAlertIU(null, null, null))).containsExactlyInAnyOrder("Varlık boş olamaz",
				"Koşul boş olamaz", "Hedef fiyat boş olamaz");
	}

	private static DtoAlertIU alert(String target) {
		return new DtoAlertIU(1L, AlertCondition.ABOVE, new BigDecimal(target));
	}

	private static List<String> errors(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}
}
