// P-13.9 – Maven sürecinin testleri: sahte mvnw ile, gerçek Maven açılmaz
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.testwriter.Build.Result;

class MavenTest {

	private static final Duration LONG = Duration.ofSeconds(30);

	@TempDir
	private Path project;

	@Test
	@DisplayName("NFR-SEC-02 / NFR-CI-09 LLM'in yazdığı kodun süreci anahtarları ve bilinmeyen değişkenleri görmez")
	void hidesSecrets() throws Exception {
		script("set", "env");
		Map<String, String> env = new HashMap<>(System.getenv());
		env.putAll(Map.of("GEMINI_API_KEY", "gizli-1", "GROQ_API_KEY", "gizli-2", "TEST_USER_PASSWORD", "gizli-3",
				"YARIN_EKLENEN", "gizli-4", "MAVEN_ARGS", "-Dgorunen=evet"));

		Result result = new Maven(project, env).run(LONG);

		assertTrue(result.output().contains("-Dgorunen=evet"), result.output());
		assertFalse(result.output().contains("gizli"), "Anahtar göründü");
		assertFalse(result.output().contains("GEMINI"), "Anahtarın adı göründü");
	}

	// Anahtarlar gerçekte ajanın kendi ortamında durur. Java alt sürece onu olduğu gibi miras bırakır, Maven önce hepsini siler.
	@Test
	@DisplayName("NFR-SEC-02 / NFR-CI-09 ajanın kendi ortam değişkenleri LLM'in yazdığı koda miras kalmaz")
	void inheritsNothing() throws Exception {
		script("set", "env");
		// Windows'un ve kabuğun kendisinin eklediği adlar.
		Set<String> addedByShell = Set.of("PATH", "SYSTEMROOT", "COMSPEC", "PATHEXT", "PROMPT", "PWD", "OLDPWD", "SHLVL", "_");
		List<String> own = System.getenv().keySet().stream().filter(name -> !addedByShell.contains(name.toUpperCase(Locale.ROOT)))
				.toList();
		assertFalse(own.isEmpty(), "Denenecek değişken yok");

		List<String> output = new Maven(project, Map.of("PATH", System.getenv("PATH"))).run(LONG).output().lines().toList();

		assertTrue(output.stream().anyMatch(line -> line.toUpperCase(Locale.ROOT).startsWith("PATH=")), "Ortam yazdırılamadı");
		assertEquals(List.of(), own.stream().filter(name -> output.stream().anyMatch(line -> line.startsWith(name + "="))).toList());
	}

	@Test
	@DisplayName("NFR-CI-09 parametreler, çıktı ve çıkış kodu olduğu gibi taşınır")
	void returnsOutputAndExitCode() throws Exception {
		script("echo %*\r\nexit /b 3", "echo \"$@\"\nexit 3");
		Result result = new Maven(project, System.getenv()).run(LONG, "test", "-Dtest=ATest");
		assertEquals("-B test -Dtest=ATest", result.output().strip().lines().toList().getLast().strip());
		assertEquals(3, result.exitCode());
		assertTrue(result.isFinished());
	}

	@Test
	@DisplayName("NFR-CI-09 bitmeyen test, açtığı süreçlerle birlikte kapatılır")
	void stopsEndlessRun() throws Exception {
		script("ping -n 60 127.0.0.1", "sleep 60");
		long start = System.nanoTime();
		long before = children();
		Result result = new Maven(project, System.getenv()).run(Duration.ofSeconds(1));
		assertFalse(result.isFinished());
		assertTrue(System.nanoTime() - start < Duration.ofSeconds(20).toNanos(), "Süre sınırı işlemedi");
		assertEquals(before, children(), "Açık süreç kaldı");
	}

	@Test
	@DisplayName("NFR-CI-06 Maven hiç başlatılamazsa bu testin suçu sayılmaz")
	void failsWithoutWrapper() {
		assertThrows(AgentException.class,
				() -> new Maven(project.resolve("yok"), System.getenv()).run(LONG, "test"));
	}

	private static long children() {
		return ProcessHandle.current().descendants().count();
	}

	private void script(String windows, String linux) throws IOException {
		Files.writeString(project.resolve("mvnw.cmd"), "@echo off\r\n" + windows + "\r\n");
		Files.writeString(project.resolve("mvnw"), linux + "\n");
	}
}
