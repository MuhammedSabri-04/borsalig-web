// P-13.6 – Raporda ve LLM'e giden logda görünmemesi gereken değerler (NFR-SEC-02)
package com.muhammedsabri.agent.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

// İstemci kendi adımlarını zaten maskeler. Uygulamanın logu ve LLM'in yazdığı metin oradan geçmez, onlar için bu vardır.
public class Mask {

	private static final List<String> SECRET_NAMES = List.of("TEST_USER_PASSWORD", "GEMINI_API_KEY", "GROQ_API_KEY",
			"JWT_SECRET", "DB_PASSWORD");
	// ApiError'daki bilgisayar adı. Metin içinde metin olunca (\\"hostName\\") tırnaktan önce ters bölü bulunur.
	private static final Pattern HOST = Pattern.compile("(hostName\\\\*\"\\s*:\\s*\\\\*\")[^\"\\\\]*");
	private static final Pattern JWT = Pattern.compile("eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]*");

	private final List<String> secrets;

	public Mask(Map<String, String> env) {
		this.secrets = SECRET_NAMES.stream().map(env::get).filter(Objects::nonNull).filter(value -> !value.isBlank()).toList();
	}

	public String apply(String text) {
		String masked = HOST.matcher(JWT.matcher(text).replaceAll("***")).replaceAll("$1***");
		for (String secret : secrets) {
			masked = masked.replace(secret, "***");
		}
		return masked;
	}
}
