// P-13.4 – Başarısız bir LLM isteğinin anlamı
package com.muhammedsabri.agent.llm;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.langchain4j.exception.HttpException;

// status: cevap hiç gelmediyse 0. waitMillis: sunucunun istediği bekleme, söylemediyse -1.
record LlmFailure(int status, String text, long waitMillis) {

	// Kütüphane cevap başlıklarını vermez, ikisi de süreyi gövdeye de yazar.
	private static final Pattern GEMINI_WAIT = Pattern.compile("\"retryDelay\"\\s*:\\s*\"([\\d.]+s)\"");
	private static final Pattern GROQ_WAIT = Pattern.compile("try again in ((?:[\\d.]+(?:ms|h|m|s))+)");
	private static final Pattern PART = Pattern.compile("([\\d.]+)(ms|h|m|s)");

	static LlmFailure of(RuntimeException failure) {
		for (Throwable e = failure; e != null; e = e.getCause()) {
			if (e instanceof HttpException http) {
				return new LlmFailure(http.statusCode(), http.getMessage(), waitIn(http.getMessage()));
			}
		}
		Throwable root = failure;
		while (root.getCause() != null) {
			root = root.getCause();
		}
		return new LlmFailure(0, root.toString(), -1);
	}

	boolean isKeyError() {
		return LlmProvider.isKeyError(status, text);
	}

	// Kapanmış model (404) ve sınırdan büyük istek (413) her denemede aynı cevabı alır.
	boolean isWorthRetrying() {
		return status != 404 && status != 413;
	}

	// Hata modelde değil istekte ya da modelin o seferki cevabında.
	boolean isOnlyThisRequest() {
		return status == 413 || text != null && text.contains("tool_use_failed");
	}

	private static long waitIn(String body) {
		if (body == null) {
			return -1;
		}
		for (Pattern pattern : new Pattern[] { GEMINI_WAIT, GROQ_WAIT }) {
			Matcher wait = pattern.matcher(body);
			if (wait.find()) {
				return PART.matcher(wait.group(1)).results()
						.mapToLong(part -> (long) Math.ceil(Double.parseDouble(part.group(1)) * unit(part.group(2)))).sum();
			}
		}
		return -1;
	}

	private static long unit(String name) {
		return switch (name) {
			case "ms" -> 1;
			case "s" -> 1_000;
			case "m" -> 60_000;
			default -> 3_600_000;
		};
	}

	@Override
	public String toString() {
		String line = text == null ? "" : text.replaceAll("\\s+", " ").strip();
		return (status == 0 ? "" : status + " ") + (line.length() <= 200 ? line : line.substring(0, 200) + "…");
	}
}
