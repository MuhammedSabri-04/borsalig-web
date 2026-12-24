// P-9.1 – İzleme listesi oluşturma ve ad değiştirme isteği (FR-WCH-01, FR-WCH-03)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DtoWatchlistIU(
		@NotBlank(message = "Liste adı boş olamaz")
		@Size(max = 50, message = "Liste adı en fazla 50 karakter olabilir")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Liste adı geçersiz karakter içeriyor")
		String name) {

	// Boşluklar kurallardan ÖNCE atılır: "Favoriler " ile "Favoriler" iki ayrı liste olmasın.
	public DtoWatchlistIU {
		name = name == null ? null : name.strip();
	}
}
