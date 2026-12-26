// P-13.3 – Sabit senaryo 2
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World.Investor;

public class InsufficientCashScenario implements FixedScenario {

	@Override
	public String name() {
		return "Yetersiz bakiyeyle alım";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-01", "FR-TRD-01");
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

		// 1.000 × 100 = 100.000,00: hisseye yeter, 200,00 komisyona yetmez.
		stage.order("FR-TRD-01", 422, ali, id, "BUY", "THYAO", 1000);

		JsonNode order = stage.orders(ali, id).path(0);
		stage.expect(order.path("status").asText().equals("REJECTED"), "FR-TRD-01", "Emir REJECTED olarak saklanır",
				order.toString());
		JsonNode portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-01", "Reddedilen alımdan sonra", "100000.00", portfolio, "cashBalance");
		stage.expect(portfolio.path("holdings").isEmpty(), "FR-TRD-01", "Pozisyon oluşmaz", portfolio.path("holdings").toString());
		JsonNode trades = stage.act("FR-PRT-07", 200, ali.name(), "GET", "/api/v1/portfolios/" + id + "/trades", null).data();
		stage.expectMoney("FR-TRD-01", "Reddedilen alımdan sonra işlem sayısı", "0", trades, "totalElements");
	}
}
