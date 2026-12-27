// P-13.9 – Unit testlerin denetlemediği bir metot
package com.muhammedsabri.agent.testwriter;

import java.util.List;
import java.util.stream.Collectors;

// className: paketiyle birlikte. isChanged: dosya son yeşil commit'ten bu yana değişti.
public record CodeGap(String className, String method, List<Mutant> mutants, boolean isChanged) implements Gap {

	public String simpleName() {
		return className.substring(className.lastIndexOf('.') + 1);
	}

	// Bozmalardan en az birinin satırına hiçbir test uğramıyor.
	public boolean hasUnreachedLine() {
		return mutants.stream().anyMatch(mutant -> !mutant.isReached());
	}

	@Override
	public String testName() {
		return simpleName() + Character.toUpperCase(method.charAt(0)) + method.substring(1).replaceAll("\\W", "");
	}

	@Override
	public String closedBy(ExamResult result) {
		return simpleName() + "#" + method + " içinde fark edilmeyen " + result.closed().size() + " bozmayı yakalar";
	}

	@Override
	public String toString() {
		return simpleName() + "#" + method + ": " + mutants.size() + " bozma fark edilmedi, satır "
				+ mutants.stream().map(mutant -> String.valueOf(mutant.line())).distinct().collect(Collectors.joining(", "))
				+ (hasUnreachedLine() ? ", hiçbir unit testin uğramadığı satır var" : "") + (isChanged ? ", dosya yeni değişti" : "");
	}
}
