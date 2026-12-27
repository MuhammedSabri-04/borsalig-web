// P-13.3 – Sabit senaryo 6
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.World.Investor;

public class RankingScenario implements FixedScenario {

	@Override
	public String name() {
		return "Lig sıralaması";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-05", "FR-LGE-12", "FR-LGE-13");
	}

	@Override
	public int investors() {
		return 2;
	}

	@Override
	public void play(Stage stage) {
		Investor ali = stage.investor(1);
		Investor veli = stage.investor(2);
		stage.setPrice("THYAO", "100");
		JsonNode league = stage.createLeague(ali);
		stage.setClock("2026-12-21T10:01:00");
		stage.join(200, "FR-LGE-03", veli, league);
		stage.expectRanking("FR-LGE-12", "Eşitlikte önce katılan üstte,", league, "yatirimci1 50000.00", "yatirimci2 50000.00");

		// 100 × 100 = 10.000,00 + komisyon 20,00: Ali 49.980,00.
		stage.setClock("2026-12-21T11:00:00");
		stage.order("FR-TRD-02", 200, ali, stage.leaguePortfolio(ali, league), "BUY", "THYAO", 100);
		stage.expectRanking("FR-LGE-12", "Ali 20,00 komisyon ödeyince", league, "yatirimci2 50000.00", "yatirimci1 49980.00");

		// 39.980,00 nakit + 100 × 101.
		stage.setPrice("THYAO", "101");
		stage.expectRanking("FR-LGE-13", "THYAO 101 olunca", league, "yatirimci1 50080.00", "yatirimci2 50000.00");
	}
}
