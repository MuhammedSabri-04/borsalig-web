// P-13.5 – Keşfin bir hedefi
package com.muhammedsabri.agent.explore;

// attempt: neyin kırılmaya çalışılacağı. byLlm: hedefi LLM mi seçti, Java mı tamamladı.
public record Goal(Requirement requirement, String attempt, boolean byLlm) {
}
