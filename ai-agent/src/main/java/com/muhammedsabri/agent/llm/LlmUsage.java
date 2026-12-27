// P-13.4 – Bir modelin bu çalışmadaki kullanımı
package com.muhammedsabri.agent.llm;

// calls: başarısız denemeler dahil.
public record LlmUsage(String provider, String model, int calls, long inputTokens, long outputTokens) {
}
