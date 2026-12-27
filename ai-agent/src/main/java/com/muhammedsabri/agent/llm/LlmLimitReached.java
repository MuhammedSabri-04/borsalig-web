// P-13.4 – İstek veya süre sınırı doldu
package com.muhammedsabri.agent.llm;

// Kesinti değildir: keşif o ana kadar bulduklarıyla normal biter.
public class LlmLimitReached extends RuntimeException {

	LlmLimitReached(String reason) {
		super(reason);
	}
}
