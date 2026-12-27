// P-13.11 – Onarım testlerinin küçük projesi ve Maven'ın yerine geçen sahte derleyici
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import com.muhammedsabri.agent.testwriter.Build;

// answer: komuttan sonra ne olacağı. Rapor yazacaksa report() çağırır.
public class FakeProject implements Build {

	public static final String TEST = "src/test/java/com/muhammedsabri/unit/service/OrderServiceImplTest.java";
	public static final String CLASS = "com.muhammedsabri.unit.service.OrderServiceImplTest";
	public static final Result OK = new Result(0, "", true);
	public static final Result FAILED = new Result(1, "[ERROR] There are test failures.", true);
	public static final String CODE = """
			// P-6.2 – emir testleri
			package com.muhammedsabri.unit.service;

			import static org.assertj.core.api.Assertions.assertThat;

			import org.junit.jupiter.api.DisplayName;
			import org.junit.jupiter.api.Test;

			import com.muhammedsabri.service.impl.OrderServiceImpl;

			class OrderServiceImplTest {

				@Test
				@DisplayName("FR-TRD-01 alım nakdi düşürür")
				void buys() {
					assertThat(service.buy(7L)).isEqualTo("98998");
				}

				@Test
				@DisplayName("FR-TRD-02 satım nakdi artırır")
				void sells() {
					assertThat(service.sell(7L)).isEqualTo("101");
				}
			}
			""";

	public final Path root;
	public final List<String> commands = new ArrayList<>();
	public Function<String, Result> answer = command -> OK;

	public FakeProject(Path root) {
		this.root = root.toAbsolutePath().normalize();
		write("docs/requirements.md", """
				| FR-TRD-01 | Alım | — | Komisyon binde 1 | — |
				| FR-TRD-02 | Satım | — | Komisyon binde 1 | — |
				""");
		write("src/main/java/com/muhammedsabri/service/impl/OrderServiceImpl.java", "class OrderServiceImpl {\n}\n");
		write(TEST, CODE);
	}

	public String git(String... args) throws Exception {
		List<String> command = new ArrayList<>(List.of("git", "-c", "user.name=test", "-c", "user.email=test@example.com", "-c",
				"core.autocrlf=false", "-c", "commit.gpgsign=false"));
		command.addAll(List.of(args));
		Process process = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start();
		String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
		if (process.waitFor() != 0) {
			throw new IllegalStateException(text);
		}
		return text;
	}

	// Projenin o anki hâlini commit'ler, numarasını döndürür.
	public String commit() throws Exception {
		git("add", "docs", "src");
		git("commit", "-q", "--allow-empty", "-m", "değişiklik");
		return git("rev-parse", "HEAD");
	}

	@Override
	public Result run(Duration limit, String... args) {
		String command = String.join(" ", args);
		commands.add(command);
		return answer.apply(command);
	}

	public void write(String file, String text) {
		try {
			Files.createDirectories(root.resolve(file).getParent());
			Files.writeString(root.resolve(file), text);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public String read(String file) {
		return BrokenTestFinder.read(root.resolve(file));
	}

	// cases: "ad", "ad failure mesaj" ya da "ad error mesaj".
	public Result report(String className, String... cases) {
		StringBuilder xml = new StringBuilder("<testsuite skipped='0'>");
		boolean isBroken = false;
		for (String each : cases) {
			String[] parts = each.split(" ", 3);
			xml.append("<testcase classname='").append(className).append("' name='").append(parts[0]).append("'>");
			if (parts.length == 3) {
				isBroken = true;
				xml.append("<").append(parts[1]).append(" type='java.lang.AssertionError' message='").append(parts[2]).append("'>")
						.append("java.lang.AssertionError\n\tat com.muhammedsabri.unit.X.y(X.java:9)\n\tat org.junit.Z\n</").append(parts[1])
						.append("><system-out>10:00 INFO başladı\n10:01 ERROR komisyon hesaplanamadı\n</system-out>");
			}
			xml.append("</testcase>");
		}
		write("target/surefire-reports/TEST-" + className + ".xml", xml.append("</testsuite>").toString());
		return isBroken ? FAILED : OK;
	}

	// PIT raporu, bozmaları yakalayan metotlarla.
	public Result mutations(String... killers) {
		write("target/onarim/mutations.xml", "<mutations><mutation status='KILLED'><killingTests>" + String.join("|",
				Arrays.stream(killers).map(each -> CLASS + ".[engine:junit-jupiter]/[class:" + CLASS + "]/[method:" + each + "()]").toList())
				+ "</killingTests></mutation></mutations>");
		return OK;
	}

	public static Result compileError(String file, int line, String message) {
		return new Result(1, """
				[INFO] Compiling 110 source files
				[ERROR] COMPILATION ERROR :\s
				[INFO] -------------------------------------------------------------
				[ERROR] /C:/proje/%s:[%d,20] %s
				[INFO] 1 error
				[INFO] BUILD FAILURE
				[ERROR] /C:/proje/%s:[%d,20] %s
				""".formatted(file, line, message, file, line, message), true);
	}
}
