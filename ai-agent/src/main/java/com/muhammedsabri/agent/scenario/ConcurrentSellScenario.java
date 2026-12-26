// P-13.3 – Sabit senaryo 3
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.World.Investor;

public class ConcurrentSellScenario implements FixedScenario {

	@Override
	public String name() {
		return "Aynı anda iki satış";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-02", "FR-TRD-19");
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
		stage.order("FR-TRD-02", 200, ali, id, "BUY", "THYAO", 10);

		// Eldeki 10 adedin tamamı aynı anda iki kez satılmak istenir.
		Request sell = stage.orderRequest(ali, id, "SELL", "THYAO", 10);
		List<Integer> statuses = stage.together(List.of(sell, sell)).stream().map(step -> step.status()).sorted().toList();
		stage.expect(statuses.equals(List.of(200, 409)) || statuses.equals(List.of(200, 422)), "FR-TRD-19",
				"Tam olarak biri 200, diğeri 409 veya 422", statuses.toString());

		// 100.000 − 1.002,00 + (1.000,00 − 2,00).
		JsonNode portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-19", "Tek satış kadar artan", "99996.00", portfolio, "cashBalance");
		stage.expect(portfolio.path("holdings").isEmpty(), "INV-02", "Pozisyon kalmaz", portfolio.path("holdings").toString());
	}
}
