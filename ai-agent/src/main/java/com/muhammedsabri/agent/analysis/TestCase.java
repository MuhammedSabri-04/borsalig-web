// P-13.5 – Bir test metodu
package com.muhammedsabri.agent.analysis;

import java.nio.file.Path;
import java.util.Set;

// rules: adında geçen FR/NFR/INV numaraları. Boşsa test hiçbir gereksinime bağlı değildir (NFR-TST-07).
public record TestCase(Path file, String className, String method, String displayName, Set<String> rules) {
}
