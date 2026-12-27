// P-13.2 – Java hakemi: INV-01 … INV-06 ve NFR-API-09
package com.muhammedsabri.agent.referee;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.referee.SnapshotReader.ReadFailed;

// Kararı LLM değil bu sınıf verir (K14): requirements.md "Invariant'lar" bölümündeki "Denetim" maddelerini her adımdan
// sonra uygular. INV-07 (sahiplik) ve INV-08 (yetki) burada yoktur: onlar "şu istek 403 almalı" biçimindedir, isteği
// atan sabit senaryolarda denetlenir (P-13.3).
//
// Her World için yeni bir Referee kurulur, önceki denetimleri hatırlar.
public class Referee {

	private final World world;
	private final SnapshotReader reader;
	private final TradingRules tradingRules = new TradingRules();
	private Snapshot previous;
	private int auditedSteps;

	public Referee(World world) {
		this.world = world;
		this.reader = new SnapshotReader(world);
	}

	// Son denetimden bu yana atılan istekleri ve şu anki durumu denetler. Boş liste: hata yok.
	public List<Finding> audit() {
		List<Step> all = world.steps();
		List<Step> steps = all.subList(auditedSteps, all.size());
		auditedSteps = all.size();
		String after = all.isEmpty() ? "başlangıç" : all.getLast().toString();
		try {
			return judge(steps, reader.read(), after);
		} catch (ReadFailed e) {
			Findings findings = new Findings(after);
			checkServerErrors(steps, findings);
			checkServerErrors(List.of(e.step), findings);
			if (findings.list().isEmpty()) {
				// Durum okunamadıysa "hata yok" denmez, ajan durur ve deploy da durur.
				throw new AgentException("Denetim yapılamadı: " + e.step + " " + e.step.response());
			}
			return findings.list();
		}
	}

	List<Finding> judge(List<Step> steps, Snapshot now, String after) {
		Findings findings = new Findings(after);
		checkServerErrors(steps, findings);
		for (Snapshot.PortfolioView portfolio : now.portfolios()) {
			PortfolioRules.check(portfolio, now, findings);
		}
		for (Snapshot.LeagueView league : now.leagues().values()) {
			LeagueRules.check(league, previous == null ? null : previous.leagues().get(league.id()),
					now.portfolios().stream()
							.filter(portfolio -> portfolio.leagueId() != null && portfolio.leagueId() == league.id()).toList(),
					findings);
		}
		tradingRules.check(steps, previous, now, findings);
		previous = now;
		return findings.list();
	}

	private static void checkServerErrors(List<Step> steps, Findings findings) {
		Set<String> reported = new HashSet<>();
		for (Step step : steps) {
			// Aynı istek onlarca bozuk gövdeyle denenir (senaryo 10): rapora istek başına ilk örnek girer.
			if (step.status() >= 500 && reported.add(step.request().toString())) {
				findings.require(false, "NFR-API-09", step.request() + " 5xx dönmez",
						"gövde " + shorten(step.body()) + " → " + step.status() + " " + step.response());
			}
		}
	}

	private static String shorten(String body) {
		return body == null || body.length() <= 200 ? body : body.substring(0, 200) + "…";
	}
}
