// P-6.4 – Fiyat geçmişi isteği: ?limit= (FR-MKT-05)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record DtoPriceQueryIU(
		@Min(value = 1, message = "Kayıt sayısı en az 1 olabilir")
		@Max(value = 1000, message = "Kayıt sayısı en fazla 1000 olabilir")
		Integer limit) {

	public DtoPriceQueryIU {
		limit = limit == null ? 100 : limit;
	}
}
