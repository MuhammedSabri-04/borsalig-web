// P-13.1 – Komut satırı parametreleri
package com.muhammedsabri.agent;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

// Biçim: --ad=değer. log, summary ve baseSha verilmeyebilir, o zaman null'dır.
public record AgentOptions(String target, Path requirements, Path testsDir, Path log, Path report, Path summary,
		String baseSha, int maxSeconds, int maxLlmCalls) {

	private static final Set<String> NAMES = Set.of("target", "requirements", "tests-dir", "log", "report", "summary",
			"base-sha", "max-seconds", "max-llm-calls");

	public static AgentOptions parse(String[] args) {
		Map<String, String> values = new HashMap<>();
		for (String arg : args) {
			int equals = arg.indexOf('=');
			// Yanlış yazılan parametre sessizce atlanmaz: --max-second=600 yazan, sınırın değiştiğini sanırdı.
			if (!arg.startsWith("--") || equals < 0 || !NAMES.contains(arg.substring(2, equals))) {
				throw new AgentException("Bilinmeyen parametre: " + arg);
			}
			values.put(arg.substring(2, equals), arg.substring(equals + 1));
		}
		if (!values.containsKey("target")) {
			throw new AgentException("--target zorunlu, örnek: --target=http://localhost:8080");
		}
		return new AgentOptions(values.get("target"),
				Path.of(values.getOrDefault("requirements", "docs/requirements.md")),
				Path.of(values.getOrDefault("tests-dir", "src/test/java")),
				optionalPath(values.get("log")),
				Path.of(values.getOrDefault("report", "ai-report.json")),
				optionalPath(values.get("summary")),
				values.get("base-sha"),
				number(values, "max-seconds", 120),
				number(values, "max-llm-calls", 30));
	}

	private static Path optionalPath(String value) {
		return value == null ? null : Path.of(value);
	}

	private static int number(Map<String, String> values, String name, int defaultValue) {
		String value = values.get(name);
		if (value == null) {
			return defaultValue;
		}
		try {
			int number = Integer.parseInt(value);
			if (number > 0) {
				return number;
			}
		} catch (NumberFormatException e) {
			// Aşağıdaki açıklayıcı hata verilir.
		}
		throw new AgentException("--" + name + " pozitif bir sayı olmalı: " + value);
	}
}
