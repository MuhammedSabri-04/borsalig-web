// P-13.9 – AI ajanı yazdı: FR-TRD-03: Satış durumu denenmiyor
package com.muhammedsabri.ai;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.support.TradingIntegrationTest;

class FrTrd03ApiTest extends TradingIntegrationTest {

	@Test
	@DisplayName("FR-TRD-03 Komisyon alım ve satımda 0,002 oranlı piyasada 2,00 tutar üretir")
	void komisyonAlimVeSatimOran0002() throws Exception {
		Investor investor = investor("10000.00");
		Long marketId = addMarket("00:00", "00:00", true);
		Long sectorId = addSector();
		Long instrumentId = addInstrument(marketId, sectorId);

		jdbcTemplate.update("UPDATE markets SET commission_rate = ? WHERE id = ?", new BigDecimal("0.0020"), marketId);
		setPrice(instrumentId, "100.00");

		order(investor, OrderSide.BUY, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(2.0));

		order(investor, OrderSide.SELL, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(2.0));
	}

	@Test
	@DisplayName("FR-TRD-03 Komisyon alım ve satımda 0,001 oranlı piyasada 1,00 tutar üretir")
	void komisyonAlimVeSatimOran0001() throws Exception {
		Investor investor = investor("10000.00");
		Long marketId = addMarket("00:00", "00:00", true);
		Long sectorId = addSector();
		Long instrumentId = addInstrument(marketId, sectorId);

		jdbcTemplate.update("UPDATE markets SET commission_rate = ? WHERE id = ?", new BigDecimal("0.0010"), marketId);
		setPrice(instrumentId, "100.00");

		order(investor, OrderSide.BUY, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(1.0));

		order(investor, OrderSide.SELL, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(1.0));
	}
}
