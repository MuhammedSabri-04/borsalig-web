// P-13.3 – Bir senaryonun sonucu
package com.muhammedsabri.agent.scenario;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.referee.Finding;

public record ScenarioResult(String name, List<String> rules, List<Finding> findings, List<Step> steps, long millis) {

	@JsonIgnore
	public boolean isRed() {
		return findings.stream().anyMatch(Finding::isRed);
	}

	@Override
	public String toString() {
		return "%s %s %s, %d istek, %.1f sn".formatted(isRed() ? "✗" : "✓", name, rules, steps.size(), millis / 1000.0);
	}
}
