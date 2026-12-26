// P-13.3 – Sabit senaryo 5
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World.Investor;

public class EqualStartScenario implements FixedScenario {

	@Override
	public String name() {
		return "Ligde eşit başlangıç";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-04", "FR-LGE-03", "FR-LGE-05");
	}

	@Override
	public int investors() {
		return 3;
	}

	@Override
	public void play(Stage stage) {
		Investor ali = stage.investor(1);
		Investor veli = stage.investor(2);
		JsonNode league = stage.createLeague(ali);
		stage.join(200, "FR-LGE-03", veli, league);
		for (Investor investor : List.of(ali, veli)) {
			JsonNode portfolio = stage.portfolio(investor, stage.leaguePortfolio(investor, league));
			stage.expectMoney("INV-04", investor.name() + " lig portföyü", "50000.00", portfolio, "cashBalance");
		}

		stage.setClock("2026-12-21T11:00:00");
		stage.join(422, "FR-LGE-05", stage.investor(3), league);
		JsonNode started = stage.act("FR-LGE-11", 200, ali.name(), "GET", "/api/v1/leagues/" + league.path("id").asLong(), null)
				.data();
		stage.expectMoney("INV-04", "Başlamış ligde", "2", started, "memberCount");
	}
}
