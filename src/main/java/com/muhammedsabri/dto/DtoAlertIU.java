// P-9.3 – Fiyat alarmı kurma isteği (FR-ALR-01)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import com.muhammedsabri.model.AlertCondition;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public record DtoAlertIU(
		@NotNull(message = "Varlık boş olamaz")
		Long instrumentId,

		@NotNull(message = "Koşul boş olamaz")
		AlertCondition condition,

		@NotNull(message = "Hedef fiyat boş olamaz")
		@DecimalMin(value = "0.0001", message = "Hedef fiyat en az 0,0001 olabilir")
		@Digits(integer = 10, fraction = 4, message = "Hedef fiyat en fazla 10 tam ve 4 ondalık haneli olabilir")
		BigDecimal targetPrice) {
}
