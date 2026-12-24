// P-9.1 – İzleme listesindeki varlık (FR-WCH-02)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import com.muhammedsabri.model.Instrument;

// active: pasif varlık listede kalır, istemci onu bu alanla ayırt eder (S15).
public record DtoWatchlistItem(Long instrumentId, String symbol, String name, BigDecimal currentPrice, boolean active) {

	public static DtoWatchlistItem from(Instrument instrument) {
		return new DtoWatchlistItem(instrument.getId(), instrument.getSymbol(), instrument.getName(),
				instrument.getCurrentPrice(), instrument.isActive());
	}
}
