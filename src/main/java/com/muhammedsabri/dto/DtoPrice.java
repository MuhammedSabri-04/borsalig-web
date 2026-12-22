// P-6.4 – Fiyat geçmişindeki bir kayıt (FR-MKT-05)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.PriceHistory;

public record DtoPrice(BigDecimal price, LocalDateTime recordedAt) {

	public static DtoPrice from(PriceHistory history) {
		return new DtoPrice(history.getPrice(), history.getRecordedAt());
	}
}
