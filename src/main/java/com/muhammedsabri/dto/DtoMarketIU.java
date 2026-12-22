// P-6.2 – Piyasa ekleme ve düzenleme isteği (FR-MKT-06)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalTime;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// weekendOpen ve active boolean değil Boolean: ilkel tipte eksik alan, hangi alan olduğu söylenmeden
// "İstek gövdesi okunamadı" hatası verirdi. Kapanışın açılıştan önce olmaması iki alana baktığı için serviste denetlenir.
public record DtoMarketIU(
		@NotNull(message = "Piyasa kodu boş olamaz")
		@Pattern(regexp = "[A-Z0-9]{2,10}",
				message = "Piyasa kodu 2-10 karakter olmalı, sadece büyük harf (A-Z) ve rakam içerebilir")
		String code,

		@NotBlank(message = "Piyasa adı boş olamaz")
		@Size(max = 100, message = "Piyasa adı en fazla 100 karakter olabilir")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Piyasa adı geçersiz karakter içeriyor")
		String name,

		@NotNull(message = "Para birimi boş olamaz")
		@Pattern(regexp = "[A-Z]{3}", message = "Para birimi üç büyük harf olmalı (TRY gibi)")
		String currency,

		@NotNull(message = "Açılış saati boş olamaz")
		LocalTime openTime,

		@NotNull(message = "Kapanış saati boş olamaz")
		LocalTime closeTime,

		@NotNull(message = "Komisyon oranı boş olamaz")
		@DecimalMin(value = "0", message = "Komisyon oranı 0 ile 0,05 arasında olmalı")
		@DecimalMax(value = "0.05", message = "Komisyon oranı 0 ile 0,05 arasında olmalı")
		@Digits(integer = 1, fraction = 4, message = "Komisyon oranı en fazla 4 ondalık haneli olabilir")
		BigDecimal commissionRate,

		@NotNull(message = "Hafta sonu açık bilgisi boş olamaz")
		Boolean weekendOpen,

		@NotNull(message = "Aktiflik bilgisi boş olamaz")
		Boolean active) {
}
