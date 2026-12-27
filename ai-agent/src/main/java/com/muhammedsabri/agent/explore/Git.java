// P-13.11 – git'ten okuyan tek yer
package com.muhammedsabri.agent.explore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class Git {

	// text: komutun çıktısı. error: neden alınamadığı, alındıysa null.
	public record Output(String text, String error) {
	}

	private Git() {
	}

	// Sorun varsa cümlesi, yoksa null.
	private static String problemOf(String baseSha) {
		if (baseSha == null || baseSha.isBlank()) {
			return "--base-sha verilmedi";
		}
		// "--output=dosya" gibi bir değer git'e parametre olarak geçmesin.
		return baseSha.matches("[0-9a-fA-F]{7,40}") ? null : "--base-sha bir commit numarası değil: " + baseSha;
	}

	// Dosyanın o commit'teki hâli.
	public static Output show(Path repo, String baseSha, String file) {
		String problem = problemOf(baseSha);
		return problem != null ? new Output("", problem) : run(repo, "show", baseSha + ":" + file);
	}

	// O commit'ten bu yana folders içinde değişenler. context: değişen satırın çevresinden kaç satır yazılacağı.
	public static Output diff(Path repo, String baseSha, int context, String... folders) {
		String problem = problemOf(baseSha);
		if (problem != null) {
			return new Output("", problem);
		}
		List<String> args = new ArrayList<>(List.of("--no-color", "--no-ext-diff", "--unified=" + context, baseSha, "HEAD", "--"));
		args.addAll(List.of(folders));
		return run(repo, "diff", args.toArray(String[]::new));
	}

	private static Output run(Path repo, String command, String... args) {
		String name = "git " + command;
		List<String> all = new ArrayList<>(List.of("git", "-c", "core.quotepath=off", command));
		all.addAll(List.of(args));
		try {
			Path output = Files.createTempFile("ajan-git", ".txt");
			try {
				// Çıktı dosyaya yazılır: borudan okunsaydı süre sınırı işlemezdi.
				Process git = new ProcessBuilder(all).directory(repo.toFile()).redirectErrorStream(true)
						.redirectOutput(output.toFile()).start();
				if (!git.waitFor(15, TimeUnit.SECONDS)) {
					git.destroyForcibly().waitFor();
					return new Output("", name + " 15 saniyede bitmedi");
				}
				String text = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
				return git.exitValue() == 0 ? new Output(text, null)
						: new Output("", name + " alınamadı: " + text.lines().findFirst().orElse(""));
			} finally {
				Files.deleteIfExists(output);
			}
		} catch (IOException e) {
			return new Output("", name + " alınamadı: " + e.getMessage());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new Output("", name + " yarıda kesildi");
		}
	}
}
