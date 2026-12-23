// P-8.2 – Lig düzenleme isteği (FR-LGE-07)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Kurallar DtoLeagueCreateIU ile aynı.
public record DtoLeagueUpdateIU(
		@NotNull(message = "Lig adı boş olamaz")
		@Size(min = 3, max = 50, message = "Lig adı 3-50 karakter olmalı")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Lig adı geçersiz karakter içeriyor")
		String name,

		// Değiştirilemez, gönderilmeyebilir. Gönderilirse kayıtlı değerle aynı olmalı, değilse 422 (INV-04).
		BigDecimal startingBalance,

		@NotNull(message = "Başlangıç zamanı boş olamaz")
		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime startAt,

		@NotNull(message = "Bitiş zamanı boş olamaz")
		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime endAt,

		@NotEmpty(message = "En az bir piyasa seçilmeli")
		List<String> marketCodes) {

	// Boşluklar kurallardan ÖNCE atılır: " a " 3 karakter sayılmasın.
	public DtoLeagueUpdateIU {
		name = name == null ? null : name.strip();
	}
}
