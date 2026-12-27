// P-13.9 – Test yazan komutların çıktı klasörü, P-13.11 – onarım için de
package com.muhammedsabri.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.stream.Stream;

record OutputFolder(Path folder) {

	private static final String REPORT = "report.md";

	// Önceki çalışmadan kalan bir test bu çalışmanın PR'ına karışmasın.
	void requireEmpty() {
		if (Files.exists(folder)) {
			try (Stream<Path> files = Files.list(folder)) {
				if (files.findAny().isPresent()) {
					throw new AgentException("Çıktı klasörü boş değil, önce sil: " + folder);
				}
			} catch (IOException e) {
				throw new AgentException("Çıktı klasörü okunamadı: " + folder, e);
			}
		}
	}

	// files: projeye göre yol → içerik. summary null olabilir.
	void write(Map<String, String> files, String report, Path summary) {
		try {
			Files.createDirectories(folder);
			for (Map.Entry<String, String> each : files.entrySet()) {
				Path file = folder.resolve(each.getKey());
				Files.createDirectories(file.getParent());
				Files.writeString(file, each.getValue());
			}
			Files.writeString(folder.resolve(REPORT), report);
			if (summary != null) {
				Files.writeString(summary, report, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
		} catch (IOException e) {
			throw new AgentException("Testler yazılamadı: " + folder, e);
		}
	}

	@Override
	public String toString() {
		return REPORT + ", klasör " + folder;
	}
}
