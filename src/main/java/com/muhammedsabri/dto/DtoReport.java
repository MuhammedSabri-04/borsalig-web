// P-10.4 – Özet rapor (FR-RPT-01)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.util.List;

public record DtoReport(long userCount, long activeLeagueCount, long todayTradeCount, BigDecimal todayVolume,
		List<DtoInstrumentTradeCount> topInstruments, List<DtoMarketVolume> volumeByMarket) {
}
