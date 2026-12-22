// P-6.4 – Varlık ekleme isteği (FR-MKT-10)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Sembol küçük harfle de girilebilir, serviste büyük harfe çevrilir.
public record DtoInstrumentCreateIU(
		@NotNull(message = "Piyasa boş olamaz")
		Long marketId,

		@NotNull(message = "Sektör boş olamaz")
		Long sectorId,

		@NotNull(message = "Sembol boş olamaz")
		@Pattern(regexp = "[A-Za-z0-9]{1,20}",
				message = "Sembol 1-20 karakter olmalı, sadece harf (A-Z) ve rakam içerebilir")
		String symbol,

		@NotBlank(message = "Varlık adı boş olamaz")
		@Size(max = 100, message = "Varlık adı en fazla 100 karakter olabilir")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Varlık adı geçersiz karakter içeriyor")
		String name,

		@NotNull(message = "Başlangıç fiyatı boş olamaz")
		@DecimalMin(value = "0.0001", message = "Başlangıç fiyatı en az 0,0001 olabilir")
		@Digits(integer = 10, fraction = 4,
				message = "Başlangıç fiyatı en fazla 10 tam ve 4 ondalık haneli olabilir")
		BigDecimal initialPrice) {
}
