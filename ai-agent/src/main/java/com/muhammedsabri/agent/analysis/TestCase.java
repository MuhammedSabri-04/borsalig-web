// P-13.5 – Bir test metodu, P-13.6 – kodu
package com.muhammedsabri.agent.analysis;

import java.nio.file.Path;
import java.util.Set;

// rules: adında geçen FR/NFR/INV numaraları. Boşsa test hiçbir gereksinime bağlı değildir (NFR-TST-07).
// code: metodun anotasyonlarıyla birlikte kodu.
public record TestCase(Path file, String className, String method, String displayName, Set<String> rules,
		String code) {
}
