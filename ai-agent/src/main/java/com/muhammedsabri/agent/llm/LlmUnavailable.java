// P-13.4 – Hiçbir modele ulaşılamıyor (NFR-CI-07)
package com.muhammedsabri.agent.llm;

// Deploy'u durdurmaz: keşif atlanır, kararı sabit senaryolar ve hakem verir.
public class LlmUnavailable extends RuntimeException {

	LlmUnavailable(String reason) {
		super(reason);
	}
}
