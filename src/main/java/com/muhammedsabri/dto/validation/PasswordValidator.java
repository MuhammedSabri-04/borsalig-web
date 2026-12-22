// P-5.5 – @ValidPassword kuralının kontrolü
package com.muhammedsabri.dto.validation;

import java.nio.charset.StandardCharsets;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {

	private static final int MIN_CHARACTERS = 8;

	// BCrypt'in sınırı. Karakter değil bayt sayılır: Türkçe harfler UTF-8'de 2 bayttır.
	// Kontrol olmazsa BCryptPasswordEncoder.encode IllegalArgumentException fırlatır ve kayıt 500 döner.
	private static final int MAX_BYTES = 72;

	@Override
	public boolean isValid(String password, ConstraintValidatorContext context) {
		if (password == null || password.length() < MIN_CHARACTERS) {
			return false;
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			// Anotasyonun varsayılan mesajı ("en az 8 karakter") bu durumda yanlış olurdu.
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate("Şifre çok uzun (en fazla 72 bayt)").addConstraintViolation();
			return false;
		}
		return true;
	}
}
