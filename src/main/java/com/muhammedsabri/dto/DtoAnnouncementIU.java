// P-10.1 – Duyuru yayınlama ve düzenleme isteği
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DtoAnnouncementIU(
		@NotNull(message = "Başlık boş olamaz")
		@Size(min = 3, max = 100, message = "Başlık 3-100 karakter olmalı")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Başlık geçersiz karakter içeriyor")
		String title,

		// Metin çok satırlı olabilir: satır sonu ve sekme serbest, diğer kontrol karakterleri değil.
		@NotBlank(message = "Metin boş olamaz")
		@Size(max = 2000, message = "Metin en fazla 2000 karakter olabilir")
		@Pattern(regexp = "[\\P{Cntrl}\\r\\n\\t]*", message = "Metin geçersiz karakter içeriyor")
		String body) {

	// Baştaki ve sondaki boşluklar kurallardan önce atılır.
	public DtoAnnouncementIU {
		title = title == null ? null : title.strip();
		body = body == null ? null : body.strip();
	}
}
