// P-10.2 – Admin'in kullanıcı ekleme isteği (FR-USR-03)
package com.muhammedsabri.dto;

import com.muhammedsabri.dto.validation.ValidPassword;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// İlk üç alanın kuralları DtoRegisterIU ile aynıdır.
public record DtoUserCreateIU(
		@NotBlank(message = "E-posta boş olamaz")
		@Email(message = "Geçerli bir e-posta adresi girin")
		@Size(max = 254, message = "E-posta en fazla 254 karakter olabilir")
		String email,

		@ValidPassword
		String password,

		@NotBlank(message = "Görünen ad boş olamaz")
		@Size(max = 50, message = "Görünen ad en fazla 50 karakter olabilir")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Görünen ad geçersiz karakter içeriyor")
		String displayName,

		// Enum değil metin: olmayan rol 400 değil 404 almalı.
		@NotBlank(message = "Rol boş olamaz")
		String role) {
}
