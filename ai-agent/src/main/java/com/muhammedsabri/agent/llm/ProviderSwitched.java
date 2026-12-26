// P-13.4 – Yedek modele geçildi
package com.muhammedsabri.agent.llm;

// Yarım kalan hedef baştan başlar: bir modelin konuşması (düşünce imzaları, çağrı numaraları) diğerine devredilemez.
public class ProviderSwitched extends RuntimeException {

	ProviderSwitched(String reason) {
		super(reason);
	}
}
