// P-13.3 – Sabit senaryoları sırayla çalıştırır
package com.muhammedsabri.agent.scenario;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.referee.Finding;

public class ScenarioRunner {

	public static final List<FixedScenario> ALL = List.of(new BuyAndSellScenario(), new InsufficientCashScenario(),
			new ConcurrentSellScenario(), new ClosedMarketScenario(), new EqualStartScenario(), new RankingScenario(),
			new FinishedLeagueScenario(), new OwnershipScenario(), new PermissionScenario(), new BrokenRequestScenario());

	private final String target;
	private final String readyUserPassword;

	public ScenarioRunner(String target, String readyUserPassword) {
		this.target = target;
		this.readyUserPassword = readyUserPassword;
	}

	// listener: biten her senaryo hemen bildirilir. Sonraki senaryoda ajan dursa bile önceki sonuçlar logda kalır.
	public List<ScenarioResult> run(List<FixedScenario> scenarios, Consumer<ScenarioResult> listener) {
		return scenarios.stream().map(scenario -> {
			ScenarioResult result = run(scenario);
			listener.accept(result);
			return result;
		}).toList();
	}

	// Hata bulunca senaryo temiz bir dünyada bir kez daha çalışır. Tekrarlanmasa da hata kırmızıdır (K14): bazen çıkan
	// bir hata da hatadır, "tekrarlanamadı" yazısı nedenini ararken yol gösterir.
	private ScenarioResult run(FixedScenario scenario) {
		long start = System.nanoTime();
		Stage first = play(scenario);
		List<Finding> findings = first.findings();
		if (!findings.isEmpty()) {
			Set<String> again = play(scenario).findings().stream().map(Finding::rule).collect(Collectors.toSet());
			findings = findings.stream()
					.map(finding -> finding.withRepeat(again.contains(finding.rule()) ? "tekrarlandı" : "tekrarlanamadı"))
					.toList();
		}
		return new ScenarioResult(scenario.name(), scenario.rules(), findings, first.world().steps(),
				(System.nanoTime() - start) / 1_000_000);
	}

	private Stage play(FixedScenario scenario) {
		Stage stage = new Stage(World.start(target, readyUserPassword, scenario.investors()));
		try {
			scenario.play(stage);
		} catch (Stage.Stopped e) {
			// Bulgular stage'de.
		}
		return stage;
	}
}
