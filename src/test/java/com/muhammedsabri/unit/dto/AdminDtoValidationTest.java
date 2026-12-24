// P-10.5 – Duyuru isteğinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoAnnouncementIU;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class AdminDtoValidationTest {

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
	@DisplayName("FR-ANN-02 başlık boşluklar atıldıktan sonra 3-100 karakter olmalı, satır sonu içeremez")
	void duyuruBasligi() {
		assertThat(errors(title("abc"))).isEmpty();
		assertThat(errors(title(" " + "a".repeat(100) + " "))).isEmpty();
		assertThat(errors(title(" ab "))).containsExactly("Başlık 3-100 karakter olmalı");
		assertThat(errors(title("a".repeat(101)))).containsExactly("Başlık 3-100 karakter olmalı");
		assertThat(errors(title(null))).containsExactly("Başlık boş olamaz");
		assertThat(errors(title("Bakım\nvar"))).containsExactly("Başlık geçersiz karakter içeriyor");
	}

	@Test
	@DisplayName("FR-ANN-02 metin 1-2000 karakter, çok satırlı olabilir ama NUL içeremez")
	void duyuruMetni() {
		assertThat(errors(body("a"))).isEmpty();
		assertThat(errors(body("a".repeat(2000)))).isEmpty();
		assertThat(errors(body("Birinci satır\r\n\tİkinci satır"))).isEmpty();
		assertThat(errors(body("a".repeat(2001)))).containsExactly("Metin en fazla 2000 karakter olabilir");
		assertThat(errors(body(" \n "))).containsExactly("Metin boş olamaz");
		assertThat(errors(body(null))).containsExactly("Metin boş olamaz");
		assertThat(errors(body("Me\u0000tin"))).containsExactly("Metin geçersiz karakter içeriyor");
	}

	private static DtoAnnouncementIU title(String title) {
		return new DtoAnnouncementIU(title, "Metin");
	}

	private static DtoAnnouncementIU body(String body) {
		return new DtoAnnouncementIU("Başlık", body);
	}

	private static List<String> errors(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}
}
