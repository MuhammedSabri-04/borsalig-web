// P-5.5 – Görünen adı değiştirme isteği
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// email ve role alanı yok: istekte gelirse yok sayılır (FR-AUTH-13).
public record DtoProfileIU(
		@NotBlank(message = "Görünen ad boş olamaz")
		@Size(max = 50, message = "Görünen ad en fazla 50 karakter olabilir")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Görünen ad geçersiz karakter içeriyor")
		String displayName) {
}
