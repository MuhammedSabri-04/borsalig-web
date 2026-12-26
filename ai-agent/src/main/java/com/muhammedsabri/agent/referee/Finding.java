// P-13.2 – Bulunan bir hata veya şüphe
package com.muhammedsabri.agent.referee;

import com.fasterxml.jackson.annotation.JsonIgnore;

// RED: Java'nın kesin bulduğu hata, deploy'u durdurur. YELLOW: LLM'in şüphesi, sadece rapora girer (K14).
// after: hangi istekten sonra görüldüğü.
public record Finding(Type type, String rule, String expected, String actual, String after) {

	public enum Type {
		RED, YELLOW
	}

	@JsonIgnore
	public boolean isRed() {
		return type == Type.RED;
	}

	@Override
	public String toString() {
		return "[%s] %s – beklenen: %s, görülen: %s (%s)".formatted(type, rule, expected, actual, after);
	}
}
