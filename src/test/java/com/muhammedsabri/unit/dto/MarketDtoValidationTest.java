// P-6.7 – Faz 5 isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoPageIU;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class MarketDtoValidationTest {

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

	private static List<String> hataliAlanlar(Object istek) {
		return validator.validate(istek).stream().map(hata -> hata.getPropertyPath().toString()).toList();
	}
}
