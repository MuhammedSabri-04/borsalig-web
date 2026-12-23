// P-7.3 – Emir isteği (FR-TRD-08, FR-TRD-09)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// quantity neden Integer değil: Jackson 1.5'i sessizce 1 yapar, kullanıcı istemediği bir emir verirdi.
// BigDecimal ile değer olduğu gibi gelir ve @Digits ondalıklı adedi 400 ile reddeder.
public record DtoOrderIU(
		@NotNull(message = "Portföy boş olamaz")
		Long portfolioId,

		@NotNull(message = "Varlık boş olamaz")
		Long instrumentId,

		@NotNull(message = "İşlem yönü boş olamaz")
		OrderSide side,

		@NotNull(message = "Emir türü boş olamaz")
		OrderType type,

		@NotNull(message = "Adet boş olamaz")
		@Min(value = 1, message = "Adet en az 1 olmalı")
		@Max(value = Integer.MAX_VALUE, message = "Adet en fazla 2147483647 olabilir")
		@Digits(integer = 10, fraction = 0, message = "Adet en fazla 10 haneli bir tam sayı olmalı")
		BigDecimal quantity) {
}
