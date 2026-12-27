// P-13.9 – LLM'in yazdığı testin sınavı (NFR-CI-09)
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.w3c.dom.Element;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

// Kararı Java verir, LLM kendi testini puanlamaz. Test projeye geçici olarak konur ve sınav nasıl biterse bitsin silinir.
public class TestExam {

	private static final int RUNS = WrongValues.RUNS;
	private static final Duration LIMIT = TestRun.LIMIT;

	private final Path project;
	private final Requirements requirements;
	private final Build build;

	public TestExam(Path project, Requirements requirements, Build build) {
		this.project = project.toAbsolutePath().normalize();
		this.requirements = requirements;
		this.build = build;
	}

	public ExamResult take(String code, Gap gap) {
		CodeCheck check = CodeCheck.of(code, requirements, gap);
		if (!check.problems().isEmpty()) {
			return ExamResult.of(Outcome.REJECTED, String.join("\n", check.problems()));
		}
		WrongValues wrongValues = gap instanceof RuleGap ? WrongValues.of(code) : null;
		if (wrongValues != null && !wrongValues.unchecked().isEmpty()) {
			return ExamResult.of(Outcome.REJECTED, "Cevabı denetlemeyen test var, status(), jsonPath(...) veya assertThat(...) kullan: "
					+ String.join(", ", wrongValues.unchecked()));
		}
		String name = check.className();
		Path file = project.resolve("src/test/java").resolve(CodeCheck.PACKAGE.replace('.', '/')).resolve(name + ".java");
		if (Files.exists(file)) {
			return ExamResult.of(Outcome.REJECTED, "Bu adda bir test zaten var, başka ad seç: " + name);
		}
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, code);
			TestRun test = new TestRun(project, build, CodeCheck.PACKAGE + "." + name, name);
			try {
				// API testinin kalan tekrarları breakExpectations içindedir.
				ExamResult problem = test.healthy(gap instanceof RuleGap ? 1 : RUNS, "test");
				return problem != null ? problem
						: switch (gap) {
							case CodeGap each -> breakCode(name, each);
							case RuleGap each -> breakExpectations(test, file, wrongValues);
						};
			} finally {
				remove(file, test, name);
			}
		} catch (IOException e) {
			throw new AgentException("Test projeye yazılamadı: " + name, e);
		}
	}

	// Sınıfı bilerek bozar ve sadece yeni testi çalıştırır. Boşluğun bozmalarından en az biri artık yakalanmalıdır.
	private ExamResult breakCode(String name, CodeGap gap) throws IOException {
		Path directory = project.resolve("target/sinav");
		Path report = directory.resolve("mutations.xml");
		Files.deleteIfExists(report);
		Result result = build.run(LIMIT, "-Pmutasyon", "pitest:mutationCoverage", "-DtargetClasses=" + gap.className() + "*",
				"-DtargetTests=" + CodeCheck.PACKAGE + "." + name, "-DreportsDirectory=" + directory);
		if (!result.isFinished()) {
			return ExamResult.of(Outcome.UNSTABLE, "Bozma denemesi " + LIMIT.toMinutes() + " dakikada bitmedi");
		}
		if (result.exitCode() != 0 || !Files.exists(report)) {
			throw new AgentException("Mutasyon testi çalışmadı: " + TestRun.errors(result));
		}
		List<Mutant> closed = closedBy(report, gap);
		return closed.isEmpty()
				? ExamResult.of(Outcome.USELESS, "Kod bozulunca test yine geçti. Yakalanması gereken bozmalar:\n" + gap.mutants()
						.stream().map(mutant -> "satır " + mutant.line() + ": " + mutant.change()).collect(Collectors.joining("\n")))
				: new ExamResult(Outcome.PASSED, RUNS + " kez geçti, " + gap.mutants().size() + " bozmanın " + closed.size()
						+ " tanesini yakaladı", closed);
	}

	// Testin tekrarları geçmeli, beklenen değerlerin bilerek yanlış yapıldığı kopyaların hepsi kırılmalıdır.
	private ExamResult breakExpectations(TestRun test, Path file, WrongValues wrongValues) throws IOException {
		Files.writeString(file, wrongValues.code());
		Result result = test.run("test");
		if (!result.isFinished()) {
			return ExamResult.of(Outcome.UNSTABLE, "Yanlış değer denemesi " + LIMIT.toMinutes() + " dakikada bitmedi");
		}
		if (!test.hasReport()) {
			return ExamResult.of(Outcome.REJECTED, "Java denetimlerin beklenen değerini değiştiremedi, denetimleri daha sade yaz.\n"
					+ test.withoutReport(result).message());
		}
		Element report = test.report();
		Set<String> broken = new HashSet<>();
		Set<String> passed = new HashSet<>();
		TestRun.testCases(report).forEach(each -> (TestRun.isBroken(each) ? broken : passed).add(TestRun.methodOf(each)));
		if (!passed.containsAll(wrongValues.repeats()) || wrongValues.repeats().stream().anyMatch(broken::contains)) {
			return ExamResult.of(Outcome.UNSTABLE, "Test aynı veritabanında yeniden çalışınca kırıldı. Kayıtların adı her çalışmada farklı "
					+ "olsun (newCode(), newEmail()).\n" + TestRun.failures(report, wrongValues.repeats()::contains));
		}
		List<String> useless = wrongValues.checks().entrySet().stream()
				.filter(each -> passed.contains(each.getKey()) || !broken.contains(each.getKey())).map(Map.Entry::getValue).toList();
		return useless.isEmpty()
				? new ExamResult(Outcome.PASSED, RUNS + " kez geçti, " + wrongValues.checks().size()
						+ " denetimin her biri yanlış değerle kırıldı", List.of())
				: ExamResult.of(Outcome.USELESS, "Beklenen değer bilerek yanlış yapılınca test yine geçti. Hiçbir şeyi denetlemeyen:\n"
						+ String.join("\n", useless));
	}

	private List<Mutant> closedBy(Path report, CodeGap gap) {
		// Aynı satırda aynı türden iki bozma olabilir. Kalanlar tek tek düşülür, yoksa biri yakalanınca ikisi de sayılırdı.
		List<Mutant> closed = new ArrayList<>(gap.mutants());
		GapFinder.all(report, project.resolve("src/main/java"), ChangedCode.none("")).stream()
				.filter(each -> each.className().equals(gap.className()) && each.method().equals(gap.method()))
				.flatMap(each -> each.mutants().stream()).forEach(missed -> closed.stream()
						.filter(each -> each.line() == missed.line() && each.change().equals(missed.change())).findFirst()
						.ifPresent(closed::remove));
		return List.copyOf(closed);
	}

	// Derlenmiş sınıf kalsaydı silinen test sonraki çalışmalarda yine çalışırdı.
	private void remove(Path file, TestRun test, String name) throws IOException {
		Files.deleteIfExists(file);
		Files.deleteIfExists(test.reportFile());
		Files.deleteIfExists(project.resolve("target/surefire-reports/" + CodeCheck.PACKAGE + "." + name + ".txt"));
		Path classes = project.resolve("target/test-classes").resolve(CodeCheck.PACKAGE.replace('.', '/'));
		if (Files.isDirectory(classes)) {
			List<Path> compiled;
			try (Stream<Path> files = Files.list(classes)) {
				compiled = files.filter(each -> each.getFileName().toString().equals(name + ".class")
						|| each.getFileName().toString().startsWith(name + "$")).toList();
			}
			for (Path each : compiled) {
				Files.delete(each);
			}
		}
	}
}
