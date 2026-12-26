// P-13.3 – LLM olmadan, her çalışmada aynı şekilde çalışan senaryo
package com.muhammedsabri.agent.scenario;

import java.util.List;

// Beklenen değerler gereksinimlerden ve elle hesaptan gelir, uygulamanın bugünkü cevabından kopyalanmaz.
public interface FixedScenario {

	String name();

	// Denenen gereksinim ve invariant numaraları, raporda görünür.
	List<String> rules();

	int investors();

	void play(Stage stage);
}
