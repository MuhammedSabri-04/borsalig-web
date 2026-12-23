// P-8.6 – Lig isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueUpdateIU;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class LeagueDtoValidationTest {

	private static final String NAME_LENGTH = "Lig adı 3-50 karakter olmalı";
	private static final LocalDateTime START = LocalDateTime.of(2026, 12, 25, 10, 0);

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
	@DisplayName("FR-LGE-02 ad baştaki ve sondaki boşluklar atıldıktan sonra 3-50 karakter olmalı")
	void ad() {
		assertThat(nameErrors(" abc ")).isEmpty();
		assertThat(nameErrors("a".repeat(50))).isEmpty();
		assertThat(nameErrors("  ab  ")).containsExactly(NAME_LENGTH);
		assertThat(nameErrors("a".repeat(51))).containsExactly(NAME_LENGTH);
		assertThat(nameErrors("    ")).containsExactly(NAME_LENGTH);
		assertThat(nameErrors(null)).containsExactly("Lig adı boş olamaz");
		assertThat(nameErrors("Lig\u0000im")).containsExactly("Lig adı geçersiz karakter içeriyor");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "1000", "1000.00", "50000.5", "10000000" })
	@DisplayName("FR-LGE-02 başlangıç bakiyesi 1.000 ile 10.000.000 arasındadır, sınırlar dahil")
	void gecerliBakiye(String balance) {
		assertThat(balanceErrors(new BigDecimal(balance))).isEmpty();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "999.99", "10000000.01", "0", "-5000", "1000000000000" })
	@DisplayName("FR-LGE-02 aralık dışındaki başlangıç bakiyesi geçersizdir")
	void aralikDisiBakiye(String balance) {
		assertThat(balanceErrors(new BigDecimal(balance)))
				.containsExactly("Başlangıç bakiyesi 1.000 ile 10.000.000 arasında olmalı");
	}

	@Test
	@DisplayName("FR-LGE-02 / NFR-API-07 üç ondalıklı ve boş başlangıç bakiyesi geçersizdir")
	void digerGecersizBakiyeler() {
		assertThat(balanceErrors(new BigDecimal("5000.125")))
				.containsExactly("Başlangıç bakiyesi en fazla 2 ondalık haneli olabilir");
		assertThat(balanceErrors(null)).containsExactly("Başlangıç bakiyesi boş olamaz");
	}

	@Test
	@DisplayName("FR-LGE-02 / FR-LGE-07 tarihler ve en az bir piyasa zorunludur, düzenlemede bakiye gönderilmeyebilir")
	void zorunluAlanlar() {
		assertThat(validator.validate(new DtoLeagueCreateIU("Lig", BigDecimal.valueOf(5000), null, null, List.of())))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsExactlyInAnyOrder("startAt", "endAt", "marketCodes");
		assertThat(validator.validate(new DtoLeagueUpdateIU(" a ", null, null, null, null)))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsExactlyInAnyOrder("name", "startAt", "endAt", "marketCodes");
	}

	@Test
	@DisplayName("FR-LGE-10 kapsam gönderilmezse mine olur, mine ve all dışındaki değer geçersizdir")
	void kapsam() {
		assertThat(new DtoLeagueQueryIU(null).scope()).isEqualTo("mine");
		assertThat(new DtoLeagueQueryIU("").scope()).isEqualTo("mine");
		assertThat(validator.validate(new DtoLeagueQueryIU("mine"))).isEmpty();
		assertThat(validator.validate(new DtoLeagueQueryIU("all"))).isEmpty();
		assertThat(messages(new DtoLeagueQueryIU("ALL"))).containsExactly("Kapsam mine veya all olmalı");
	}

	@Test
	@DisplayName("FR-LGE-03 davet kodunun başındaki ve sonundaki boşluklar atılır, boş kod geçersizdir")
	void davetKodu() {
		assertThat(new DtoLeagueJoinIU(" abcd2345\n").inviteCode()).isEqualTo("abcd2345");
		assertThat(messages(new DtoLeagueJoinIU(" abcd2345\n"))).isEmpty();
		assertThat(messages(new DtoLeagueJoinIU("  "))).containsExactly("Davet kodu boş olamaz");
		assertThat(messages(new DtoLeagueJoinIU(null))).containsExactly("Davet kodu boş olamaz");
		assertThat(messages(new DtoLeagueJoinIU("ABCD\u00002345"))).containsExactly("Davet kodu geçersiz karakter içeriyor");
	}

	private static List<String> nameErrors(String name) {
		return messages(new DtoLeagueCreateIU(name, BigDecimal.valueOf(5000), START, START.plusDays(1), List.of("BIST")));
	}

	private static List<String> balanceErrors(BigDecimal balance) {
		return messages(new DtoLeagueCreateIU("Lig", balance, START, START.plusDays(1), List.of("BIST")));
	}

	private static List<String> messages(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}
}
