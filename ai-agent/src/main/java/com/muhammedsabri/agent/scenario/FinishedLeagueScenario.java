// P-13.3 – Sabit senaryo 7
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;

public class FinishedLeagueScenario implements FixedScenario {

	@Override
	public String name() {
		return "Biten lig";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-05", "INV-06", "FR-LGE-16", "FR-TRD-13", "FR-TRD-24");
	}

	@Override
	public int investors() {
		return 2;
	}

	@Override
	public void play(Stage stage) {
		Investor ali = stage.investor(1);
		stage.setPrice("THYAO", "100");
		JsonNode league = stage.createLeague(ali);
		stage.join(200, "FR-LGE-03", stage.investor(2), league);
		long id = stage.leaguePortfolio(ali, league);
		stage.setClock("2026-12-21T11:00:00");
		stage.order("FR-TRD-02", 200, ali, id, "BUY", "THYAO", 100);
		stage.setPrice("THYAO", "101");

		stage.setClock("2026-12-21T20:00:00");
		stage.order("FR-TRD-10", 200, ali, id, "BUY", "THYAO", 10);
		stage.act("FR-LGE-19", 200, World.VIEWER, "POST", "/api/test/leagues/" + league.path("id").asLong() + "/finish", null);

		String status = stage.orders(ali, id).path(0).path("status").asText();
		stage.expect(status.equals("CANCELLED"), "FR-TRD-24", "Lig bitince bekleyen emir CANCELLED olur", status);
		// Ali 39.980,00 nakit + 100 × 101 = 50.080,00.
		stage.expectRanking("FR-LGE-16", "Lig bitince", league, "yatirimci1 50080.00", "yatirimci2 50000.00");
		stage.order("FR-TRD-13", 422, ali, id, "BUY", "THYAO", 1);

		stage.setPrice("THYAO", "50");
		stage.expectRanking("FR-LGE-16", "Lig bittikten sonra fiyat 50 olsa da", league, "yatirimci1 50080.00",
				"yatirimci2 50000.00");
	}
}
