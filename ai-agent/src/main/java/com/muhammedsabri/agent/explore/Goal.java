// P-13.5 – Keşfin bir hedefi
package com.muhammedsabri.agent.explore;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;

// attempt: neyin kırılmaya çalışılacağı. byLlm: hedefi LLM mi seçti, Java mı tamamladı.
public record Goal(@JsonIncludeProperties({ "no", "title" }) Requirement requirement, String attempt, boolean byLlm) {
}
