// P-13.9 – PIT'in koda yaptığı, hiçbir testin fark etmediği bir bozma
package com.muhammedsabri.agent.testwriter;

import java.util.List;

// change: PIT'in açıklaması, ör. "negated conditional". isReached: bir test o satırdan geçti ama bozmayı fark etmedi.
public record Mutant(int line, String change, boolean isReached) {

	// "sector.setName(request.name());   → removed call to Sector::setName". lines: sınıfın satırları.
	String describe(List<String> lines) {
		return lines.get(line - 1).strip() + "   → " + change.replaceAll("[\\w/]+/(\\w+)", "$1");
	}
}
