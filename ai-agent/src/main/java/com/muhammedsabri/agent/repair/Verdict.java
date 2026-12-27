// P-13.11 – Kırılan test ve durumu
package com.muhammedsabri.agent.repair;

// edit: testin bu değişiklikte değişen satırları, "test değişmiş" değilse boş.
public record Verdict(BrokenTest broken, State state, String edit) {

	Verdict(BrokenTest broken, State state) {
		this(broken, state, "");
	}
}
