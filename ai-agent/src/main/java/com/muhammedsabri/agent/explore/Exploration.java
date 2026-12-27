// P-13.5 – Keşfin tamamının sonucu
package com.muhammedsabri.agent.explore;

import java.util.List;

import com.muhammedsabri.agent.referee.Finding;

// untried: sırası gelmeyen hedefler. unavailable: LLM'e neden ulaşılamadığı, ulaşıldıysa null. stopped: keşfi hangi
// sınırın bitirdiği, bütün hedefler denendiyse null.
public record Exploration(List<GoalResult> goals, List<Goal> untried, String unavailable, String stopped) {

	public List<Finding> findings() {
		return goals.stream().flatMap(goal -> goal.findings().stream()).toList();
	}
}
