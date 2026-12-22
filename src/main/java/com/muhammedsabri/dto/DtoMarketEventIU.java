// P-6.3 – Piyasa olayı isteği (FR-SIM-08)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

// targetId, targetType'a göre piyasa veya sektör id'sidir. Yüzdenin 0 olmaması serviste denetlenir (PriceServiceImpl).
public record DtoMarketEventIU(
		@NotNull(message = "Hedef türü boş olamaz")
		MarketEventTarget targetType,

		@NotNull(message = "Hedef boş olamaz")
		Long targetId,

		@NotNull(message = "Yüzde boş olamaz")
		@DecimalMin(value = "-50", message = "Yüzde -50 ile 50 arasında olmalı")
		@DecimalMax(value = "50", message = "Yüzde -50 ile 50 arasında olmalı")
		@Digits(integer = 2, fraction = 2, message = "Yüzde en fazla 2 tam ve 2 ondalık haneli olabilir")
		BigDecimal percent) {
}
