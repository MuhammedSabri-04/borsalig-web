// P-6.4 – Varlık düzenleme isteği (FR-MKT-11)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Fiyat, sembol ve piyasa alanı bilerek yok: istekte gelseler de yok sayılır, fiyatı sadece IPriceService değiştirir.
public record DtoInstrumentUpdateIU(
		@NotBlank(message = "Varlık adı boş olamaz")
		@Size(max = 100, message = "Varlık adı en fazla 100 karakter olabilir")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Varlık adı geçersiz karakter içeriyor")
		String name,

		@NotNull(message = "Sektör boş olamaz")
		Long sectorId,

		@NotNull(message = "Aktiflik bilgisi boş olamaz")
		Boolean active) {
}
