// P-13.3 – Sabit senaryo 4
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;

public class ClosedMarketScenario implements FixedScenario {

	@Override
	public String name() {
		return "Kapalı piyasada emir bekler";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-06", "FR-TRD-10", "FR-TRD-20", "FR-TRD-25");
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
		stage.setClock("2026-12-21T20:00:00");

		JsonNode order = stage.order("FR-TRD-10", 200, ali, id, "BUY", "THYAO", 10);
		stage.expect(order.path("status").asText().equals("PENDING"), "FR-TRD-10", "BIST kapalıyken emir PENDING olur",
				order.path("status").asText());
		JsonNode portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-25", "Emir beklerken", "1002.00", portfolio, "reservedCash");
		stage.expectMoney("FR-TRD-25", "Emir beklerken", "98998.00", portfolio, "availableCash");
		stage.expectMoney("FR-TRD-10", "Emir beklerken", "100000.00", portfolio, "cashBalance");

		stage.setClock("2026-12-22T10:00:00");
		stage.setPrice("THYAO", "105");
		stage.act("NFR-TST-03", 200, World.VIEWER, "POST", "/api/test/orders/process-pending", null);

		// Gerçekleşme anındaki fiyat geçerlidir: 1.050,00 + komisyon 2,10.
		String status = stage.orders(ali, id).path(0).path("status").asText();
		stage.expect(status.equals("FILLED"), "FR-TRD-20", "Piyasa açılınca emir FILLED olur", status);
		portfolio = stage.portfolio(ali, id);
		stage.expectMoney("FR-TRD-20", "Emir 105 ile gerçekleşince", "98947.90", portfolio, "cashBalance");
		stage.expectMoney("FR-TRD-20", "Emir gerçekleşince", "0", portfolio, "reservedCash");
	}
}
