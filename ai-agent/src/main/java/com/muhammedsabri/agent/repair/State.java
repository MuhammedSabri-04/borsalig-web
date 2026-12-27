// P-13.11 – Kırılan testin durumu (NFR-CI-10)
package com.muhammedsabri.agent.repair;

public enum State {
	UNSTABLE("Kararsız"),
	CODE_BROKEN("Kod bozulmuş"),
	// Bu değişiklikte düzenlenmiş ya da yeni eklenmiş test tutmuyor.
	TEST_CHANGED("Test değişmiş"),
	TEST_OUTDATED("Test uyumsuz"),
	RULE_CHANGED("Gereksinim değişmiş");

	private final String label;

	State(String label) {
		this.label = label;
	}

	// İlk üçünde teste dokunulmaz.
	public boolean isRepairable() {
		return this == TEST_OUTDATED || this == RULE_CHANGED;
	}

	@Override
	public String toString() {
		return label;
	}
}
