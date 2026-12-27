// P-13.9 – Testlerin denetlemediği bir yer: kodda (PIT buldu) ya da kuralda (LLM önerdi)
package com.muhammedsabri.agent.testwriter;

public sealed interface Gap permits CodeGap, RuleGap {

	// Yazılacak sınıfın adının başı, ör. "SectorServiceImplSave".
	String testName();

	// Testin ilk satırına ve PR'a yazılır.
	String closedBy(ExamResult result);
}
