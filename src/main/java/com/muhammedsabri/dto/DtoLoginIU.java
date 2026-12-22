// P-5.5 – Giriş isteği
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;

// Biçim ve uzunluk kuralı bilerek yok: kurala uymayan şifre de yanlış şifredir, 400 değil 401 alır (FR-AUTH-06).
public record DtoLoginIU(
		@NotBlank(message = "E-posta boş olamaz")
		String email,

		@NotBlank(message = "Şifre boş olamaz")
		String password) {
}
