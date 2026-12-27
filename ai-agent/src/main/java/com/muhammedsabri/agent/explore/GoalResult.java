// P-13.5 – Denenen bir hedefin sonucu
package com.muhammedsabri.agent.explore;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.referee.Finding;

// conclusion: LLM'in son sözü, yoksa boş metin. Kanıt değildir, model denemediğini de denemiş gibi anlatabiliyor.
// calls: LLM'in araç çağrıları. steps: bunların attığı istekler.
// turns: LLM'e kaç kez sorulduğu.
public record GoalResult(Goal goal, End end, String conclusion, List<Finding> findings, List<ToolCall> calls,
		List<Step> steps, int turns, long millis) {

	public enum End {
		DONE("tamamlandı"),
		RED("hata bulundu"),
		TURN_LIMIT("adım sınırı doldu"),
		LLM_LIMIT("süre veya istek sınırı doldu"),
		REQUEST_FAILED("model bu isteği cevaplayamadı"),
		LLM_UNAVAILABLE("LLM'e ulaşılamadı");

		private final String text;

		End(String text) {
			this.text = text;
		}

		@Override
		public String toString() {
			return text;
		}
	}

	@JsonIgnore
	public boolean isRed() {
		return findings.stream().anyMatch(Finding::isRed);
	}

	// Yorum tek satırda yazılır: "::" ile başlayan bir satırı GitHub komut sanır.
	@Override
	public String toString() {
		return "%s %s: %s [%s, %d adım, %d istek, %.1f sn]%s".formatted(isRed() ? "✗" : findings.isEmpty() ? "✓" : "?",
				goal.requirement(), goal.attempt(), end, turns, steps.size(), millis / 1000.0,
				conclusion.isEmpty() ? "" : "\n  Ajanın yorumu: " + conclusion.replaceAll("\\s+", " "));
	}
}
