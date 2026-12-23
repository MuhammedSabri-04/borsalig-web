// P-8.2 – Lig kurma isteği (FR-LGE-01, 02)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Şimdiki zamana ve öteki alana bakan tarih kuralları serviste denetlenir. Piyasa kodları sorguya hiç gitmez
// (LeagueServiceImpl.findMarkets), bu yüzden kontrol karakteri kuralı yazılmadı.
public record DtoLeagueCreateIU(
		@NotNull(message = "Lig adı boş olamaz")
		@Size(min = 3, max = 50, message = "Lig adı 3-50 karakter olmalı")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Lig adı geçersiz karakter içeriyor")
		String name,

		@NotNull(message = "Başlangıç bakiyesi boş olamaz")
		@DecimalMin(value = "1000", message = "Başlangıç bakiyesi 1.000 ile 10.000.000 arasında olmalı")
		@DecimalMax(value = "10000000", message = "Başlangıç bakiyesi 1.000 ile 10.000.000 arasında olmalı")
		@Digits(integer = 19, fraction = 2, message = "Başlangıç bakiyesi en fazla 2 ondalık haneli olabilir")
		BigDecimal startingBalance,

		@NotNull(message = "Başlangıç zamanı boş olamaz")
		// Bu ayar olmasa "07:00:00Z" değerindeki Z sessizce atılır, lig 3 saat erken başlardı. Ayarla 400 (NFR-API-08).
		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime startAt,

		@NotNull(message = "Bitiş zamanı boş olamaz")
		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime endAt,

		@NotEmpty(message = "En az bir piyasa seçilmeli")
		List<String> marketCodes) {

	// Boşluklar kurallardan ÖNCE atılır: " a " 3 karakter sayılmasın.
	public DtoLeagueCreateIU {
		name = name == null ? null : name.strip();
	}
}
