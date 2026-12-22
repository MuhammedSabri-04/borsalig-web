// P-5.5 – Şifre değiştirme isteği
package com.muhammedsabri.dto;

import com.muhammedsabri.dto.validation.ValidPassword;

import jakarta.validation.constraints.NotBlank;

// Eski şifrede uzunluk kuralı yok: kısa yazılan eski şifre "yanlış"tır, 422 alır (FR-AUTH-14).
public record DtoPasswordIU(
		@NotBlank(message = "Eski şifre boş olamaz")
		String oldPassword,

		@ValidPassword
		String newPassword) {
}
