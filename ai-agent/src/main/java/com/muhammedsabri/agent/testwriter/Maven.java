// P-13.9 – Maven'ı ayrı bir süreçte, anahtarları görmeden çalıştırır
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.muhammedsabri.agent.AgentException;

public class Maven implements Build {

	// LLM'in yazdığı kod bu süreçte çalışır. Yasak değil izin listesi: yarın eklenen bir secret kendiliğinden dışarıda kalır.
	private static final Set<String> VISIBLE = Set.of("PATH", "PATHEXT", "HOME", "USERPROFILE", "HOMEDRIVE", "HOMEPATH",
			"APPDATA", "LOCALAPPDATA", "SYSTEMROOT", "SYSTEMDRIVE", "WINDIR", "COMSPEC", "TEMP", "TMP", "TMPDIR", "LANG", "LC_ALL",
			"JAVA_HOME", "JAVA_TOOL_OPTIONS", "MAVEN_ARGS", "MAVEN_OPTS", "MAVEN_USER_HOME");

	private final Path project;
	private final Map<String, String> env;

	public Maven(Path project, Map<String, String> env) {
		this.project = project.toAbsolutePath().normalize();
		this.env = env;
	}

	@Override
	public Result run(Duration limit, String... args) {
		boolean isWindows = System.getProperty("os.name").startsWith("Windows");
		List<String> command = new ArrayList<>(
				isWindows ? List.of(project.resolve("mvnw.cmd").toString()) : List.of("sh", project.resolve("mvnw").toString()));
		command.add("-B");
		command.addAll(List.of(args));
		try {
			Path output = Files.createTempFile("ajan-maven", ".txt");
			try {
				// Çıktı dosyaya yazılır: borudan okunsaydı süre sınırı işlemezdi.
				ProcessBuilder builder = new ProcessBuilder(command).directory(project.toFile()).redirectErrorStream(true)
						.redirectOutput(output.toFile());
				builder.environment().clear();
				env.forEach((name, value) -> {
					if (VISIBLE.contains(name.toUpperCase(Locale.ROOT))) {
						builder.environment().put(name, value);
					}
				});
				Process process = builder.start();
				boolean isFinished = process.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS);
				if (!isFinished) {
					stop(process);
				}
				String text = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
				return new Result(isFinished ? process.exitValue() : -1, text, isFinished);
			} finally {
				Files.deleteIfExists(output);
			}
		} catch (IOException e) {
			throw new AgentException("Maven çalıştırılamadı: " + e.getMessage(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AgentException("Maven yarıda kesildi", e);
		}
	}

	// Testler Maven'ın açtığı ayrı bir JVM'de çalışır. Sadece Maven kapatılsaydı sonsuz döngüdeki test çalışmayı sürdürürdü.
	private static void stop(Process process) throws InterruptedException {
		List<ProcessHandle> children = process.descendants().toList();
		process.destroyForcibly().waitFor();
		children.forEach(ProcessHandle::destroyForcibly);
		for (ProcessHandle child : children) {
			child.onExit().completeOnTimeout(child, 5, TimeUnit.SECONDS).join();
		}
	}
}
