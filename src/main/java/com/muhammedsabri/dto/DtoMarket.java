// P-6.2 – Piyasa cevabı (FR-MKT-01)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.muhammedsabri.model.Market;

// open veritabanında durmaz, cevap üretilirken saate göre hesaplanır (IMarketService.isOpen).
public record DtoMarket(Long id, String code, String name, String currency, LocalTime openTime, LocalTime closeTime,
		BigDecimal commissionRate, boolean weekendOpen, boolean active, boolean open) {

	public static DtoMarket from(Market market, boolean open) {
		return new DtoMarket(market.getId(), market.getCode(), market.getName(), market.getCurrency(),
				market.getOpenTime(), market.getCloseTime(), market.getCommissionRate(), market.isWeekendOpen(),
				market.isActive(), open);
	}
}
