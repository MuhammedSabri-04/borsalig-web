// P-13.3 – Sabit senaryo 1
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World.Investor;

public class BuyAndSellScenario implements FixedScenario {

	@Override
	public String name() {
		return "Alım ve satım";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-01", "INV-03", "FR-TRD-02", "FR-TRD-05");
	}

	@Override
	public int investors() {
		return 1;
	}

	@Override
	public void play(Stage stage) {
		Investor ali = stage.investor(1);
		long id = ali.portfolioId();
		stage.setPrice("THYAO", "100");

		// 10 × 100 = 1.000,00 + %0,2 komisyon 2,00.
		stage.order("FR-TRD-02", 200, ali, id, "BUY", "THYAO", 10);
		JsonNode portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-02", "10 THYAO @100 alımdan sonra", "98998.00", portfolio, "cashBalance");
		stage.expectMoney("INV-03", "10 THYAO @100 alımdan sonra", "99998.00", portfolio, "totalValue");

		stage.setPrice("THYAO", "110");
		stage.expectMoney("INV-03", "Fiyat 110 olunca", "100098.00", stage.portfolio(ali, id), "totalValue");

		// 4 × 110 = 440,00 − komisyon 0,88. Kalan 6 × 110 = 660,00.
		stage.order("FR-TRD-05", 200, ali, id, "SELL", "THYAO", 4);
		portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-05", "4 THYAO @110 satıştan sonra", "99437.12", portfolio, "cashBalance");
		stage.expectMoney("INV-03", "4 THYAO @110 satıştan sonra", "100097.12", portfolio, "totalValue");
		stage.expectMoney("FR-TRD-05", "4 THYAO @110 satıştan sonra THYAO", "6", portfolio.path("holdings").path(0),
				"quantity");
	}
}
