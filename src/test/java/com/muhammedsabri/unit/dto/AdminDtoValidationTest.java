// P-10.5 – Duyuru, kullanıcı ve rol yönetimi isteklerinin alan kuralları
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.dto.DtoRegisterIU;
import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserFilterIU;
import com.muhammedsabri.dto.DtoUserRoleIU;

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

	// Aynı değerler iki istekte de aynı hataları vermeli: kurallar birbirinden kopmasın.
	@ParameterizedTest(name = "[{index}] {3}")
	@MethodSource("kullanicilar")
	@DisplayName("FR-USR-03 / FR-AUTH-04 Admin'in eklediği kullanıcının alan kuralları kayıttakiyle aynıdır")
	void kullaniciEkleme(String email, String password, String displayName, int errorCount) {
		List<String> errors = errors(new DtoUserCreateIU(email, password, displayName, "VIEWER"));

		assertThat(errors).hasSize(errorCount);
		assertThat(errors).containsExactlyInAnyOrderElementsOf(errors(new DtoRegisterIU(email, password, displayName)));
	}

	static Stream<Arguments> kullanicilar() {
		return Stream.of(Arguments.of("ali@x.com", "dogru-sifre", "Ali", 0),
				Arguments.of("a".repeat(50) + "@" + "b.".repeat(110) + "com", "dogru-sifre", "Ali", 1),
				Arguments.of("ali", "dogru-sifre", "Ali", 1), Arguments.of("ali@x.com", "1234567", "Ali", 1),
				Arguments.of("ali@x.com", "dogru-sifre", "a".repeat(51), 1),
				Arguments.of("ali@x.com", "dogru-sifre", "Ali\u0000", 1), Arguments.of(null, null, null, 3));
	}

	@Test
	@DisplayName("FR-USR-03 / FR-USR-04 / FR-USR-05 rol ve aktiflik boş olamaz, arama metni NUL içeremez")
	void kullaniciYonetimi() {
		assertThat(errors(new DtoUserCreateIU("ali@x.com", "dogru-sifre", "Ali", " "))).containsExactly("Rol boş olamaz");
		assertThat(errors(new DtoUserRoleIU(null))).containsExactly("Rol boş olamaz");
		assertThat(errors(new DtoUserRoleIU("VIEWER"))).isEmpty();
		assertThat(errors(new DtoUserActiveIU(null))).containsExactly("Aktiflik boş olamaz");
		assertThat(errors(new DtoUserActiveIU(false))).isEmpty();
		assertThat(errors(new DtoUserFilterIU("a\u0000", null)))
				.containsExactly("Arama metni geçersiz karakter içeriyor");
		assertThat(errors(new DtoUserFilterIU(null, null))).isEmpty();
	}

	@Test
	@DisplayName("FR-ROLE-03 yetki listesi gönderilmeli ve içinde null olamaz, boş liste geçerlidir")
	void yetkiListesi() {
		assertThat(errors(new DtoRolePermissionsIU(null))).containsExactly("Yetki listesi gönderilmeli");
		assertThat(errors(new DtoRolePermissionsIU(Collections.singletonList(null))))
				.containsExactly("Yetki kodu boş olamaz");
		assertThat(errors(new DtoRolePermissionsIU(List.of()))).isEmpty();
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
