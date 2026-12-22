// P-6.4 – Varlık cevabı (FR-MKT-03, FR-MKT-04)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

import com.muhammedsabri.model.Instrument;

public record DtoInstrument(Long id, String symbol, String name, String marketCode, Long sectorId, String sectorName,
		BigDecimal currentPrice, boolean active) {

	// Piyasa ve sektör LAZY'dir: bu metot transaction içinde, yani serviste çağrılır.
	public static DtoInstrument from(Instrument instrument) {
		return new DtoInstrument(instrument.getId(), instrument.getSymbol(), instrument.getName(),
				instrument.getMarket().getCode(), instrument.getSector().getId(), instrument.getSector().getName(),
				instrument.getCurrentPrice(), instrument.isActive());
	}
}
