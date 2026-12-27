// P-13.9 – PIT'in koda yaptığı, hiçbir testin fark etmediği bir bozma
package com.muhammedsabri.agent.testwriter;

// change: PIT'in açıklaması, ör. "negated conditional". isReached: bir test o satırdan geçti ama bozmayı fark etmedi.
public record Mutant(int line, String change, boolean isReached) {
}
