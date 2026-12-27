// P-13.9 – AI ajanı yazdı: FR-TRD-03: Satım işleminde komisyonun uygulandığı denenmemiş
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
	@DisplayName("FR-TRD-03 Komisyon alım ve satım işlemlerinde uygulanır: oranı 0,002 olan piyasada satım komisyonu 2,00")
	void satimKomisyonuOrani0002() throws Exception {
		Long marketId = addMarket("00:00", "00:00", true);
		jdbcTemplate.update("UPDATE markets SET commission_rate = ? WHERE id = ?", new BigDecimal("0.0020"), marketId);
		Long instrumentId = addInstrument(marketId, addSector());
		setPrice(instrumentId, "100.00");

		Investor investor = investor("5000.00");
		order(investor, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());

		order(investor, OrderSide.SELL, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(2.0));
	}

	@Test
	@DisplayName("FR-TRD-03 Komisyon alım ve satım işlemlerinde uygulanır: oranı 0,001 olan piyasada satım komisyonu 1,00")
	void satimKomisyonuOrani0001() throws Exception {
		Long marketId = addMarket("00:00", "00:00", true);
		jdbcTemplate.update("UPDATE markets SET commission_rate = ? WHERE id = ?", new BigDecimal("0.0010"), marketId);
		Long instrumentId = addInstrument(marketId, addSector());
		setPrice(instrumentId, "100.00");

		Investor investor = investor("5000.00");
		order(investor, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());

		order(investor, OrderSide.SELL, instrumentId, 10)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.commission").value(1.0));
	}
}
