// P-6.6 – Testin belirlediği fiyat: ?price= (NFR-TST-01)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

// Kurallar DtoInstrumentCreateIU.initialPrice ile aynıdır.
public record DtoTestPriceIU(
		@NotNull(message = "Fiyat boş olamaz")
		@DecimalMin(value = "0.0001", message = "Fiyat en az 0,0001 olabilir")
		@Digits(integer = 10, fraction = 4, message = "Fiyat en fazla 10 tam ve 4 ondalık haneli olabilir")
		BigDecimal price) {
}
