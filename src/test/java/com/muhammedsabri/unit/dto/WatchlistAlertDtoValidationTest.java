// P-9.5 – İzleme listesi isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;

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

	private static List<String> errors(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}
}
