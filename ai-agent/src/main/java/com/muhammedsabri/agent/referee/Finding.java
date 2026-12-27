// P-13.2 – Bulunan bir hata veya şüphe, P-13.3 – tekrar denemesinin sonucu, P-13.5 – LLM'in şüphesi
package com.muhammedsabri.agent.referee;

import com.fasterxml.jackson.annotation.JsonIgnore;

// RED: Java'nın kesin bulduğu hata, deploy'u durdurur. YELLOW: LLM'in şüphesi, sadece rapora girer (K14).
// after: hangi istekten sonra görüldüğü. repeat: ikinci denemenin sonucu ("tekrarlandı"), denenmediyse null.
public record Finding(Type type, String rule, String expected, String actual, String after, String repeat) {

	public enum Type {
		RED, YELLOW
	}

	public static Finding red(String rule, String expected, String actual, String after) {
		return new Finding(Type.RED, rule, expected, actual, after, null);
	}

	public static Finding yellow(String rule, String expected, String actual, String after) {
		return new Finding(Type.YELLOW, rule, expected, actual, after, null);
	}

	public Finding withRepeat(String result) {
		return new Finding(type, rule, expected, actual, after, result);
	}

	@JsonIgnore
	public boolean isRed() {
		return type == Type.RED;
	}

	@Override
	public String toString() {
		return "[%s] %s – beklenen: %s, görülen: %s (%s)%s".formatted(type, rule, expected, actual, after,
				repeat == null ? "" : ", " + repeat);
	}
}
