// P-5.5 – Kayıt isteği
package com.muhammedsabri.dto;

import com.muhammedsabri.dto.validation.ValidPassword;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// role alanı bilerek yok: istekte "role": "ADMIN" gelse de okunmaz, kayıt olan herkes Yatırımcı olur (FR-AUTH-02).
public record DtoRegisterIU(
		@NotBlank(message = "E-posta boş olamaz")
		@Email(message = "Geçerli bir e-posta adresi girin")
		@Size(max = 254, message = "E-posta en fazla 254 karakter olabilir")
		String email,

		@ValidPassword
		String password,

		@NotBlank(message = "Görünen ad boş olamaz")
		@Size(max = 50, message = "Görünen ad en fazla 50 karakter olabilir")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Görünen ad geçersiz karakter içeriyor")
		String displayName) {
}
