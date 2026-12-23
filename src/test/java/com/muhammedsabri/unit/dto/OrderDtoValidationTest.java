// P-7.6 – Emir isteğinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class OrderDtoValidationTest {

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

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "1", "2147483647" })
	@DisplayName("FR-TRD-08 adet 1 ile 2147483647 arasındadır, sınırlar dahil")
	void gecerliAdet(String quantity) {
		assertThat(messages(new BigDecimal(quantity))).isEmpty();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "0", "-1" })
	@DisplayName("FR-TRD-08 adet 1'den küçük olamaz")
	void kucukAdet(String quantity) {
		assertThat(messages(new BigDecimal(quantity))).containsExactly("Adet en az 1 olmalı");
	}

	@Test
	@DisplayName("FR-TRD-08 ondalıklı, kolona sığmayan ve boş adet geçersizdir")
	void digerGecersizAdetler() {
		assertThat(messages(new BigDecimal("1.5"))).containsExactly("Adet en fazla 10 haneli bir tam sayı olmalı");
		assertThat(messages(new BigDecimal("2147483648"))).containsExactly("Adet en fazla 2147483647 olabilir");
		assertThat(messages(null)).containsExactly("Adet boş olamaz");
	}

	@Test
	@DisplayName("FR-TRD-08 / FR-TRD-09 portföy, varlık, yön ve tür zorunludur")
	void zorunluAlanlar() {
		assertThat(validator.validate(new DtoOrderIU(null, null, null, null, BigDecimal.ONE)))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsExactlyInAnyOrder("portfolioId", "instrumentId", "side", "type");
	}

	private static Iterable<String> messages(BigDecimal quantity) {
		return validator.validate(new DtoOrderIU(1L, 2L, OrderSide.BUY, OrderType.MARKET, quantity)).stream()
				.map(ConstraintViolation::getMessage).toList();
	}
}
