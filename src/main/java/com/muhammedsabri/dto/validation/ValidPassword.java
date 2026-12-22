// P-5.5 – Şifre kuralı anotasyonu
package com.muhammedsabri.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// FR-AUTH-04: en az 8 karakter, en fazla 72 bayt. Kural tek yerde durur; kayıt ve şifre değiştirme bunu kullanır.
@Documented
@Constraint(validatedBy = PasswordValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

	String message() default "Şifre en az 8 karakter olmalı";

	// groups ve payload'ı Bean Validation her kural anotasyonunda zorunlu tutar, burada kullanılmıyor.
	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};
}
