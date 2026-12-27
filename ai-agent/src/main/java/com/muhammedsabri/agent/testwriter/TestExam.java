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
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

// Kararı Java verir, LLM kendi testini puanlamaz. Test projeye geçici olarak konur ve sınav nasıl biterse bitsin silinir.
public class TestExam {

	private static final int RUNS = WrongValues.RUNS;
	private static final Duration LIMIT = Duration.ofMinutes(3);
	private static final int MESSAGE_LIMIT = 1_500;
	private static final String COMPILE_ERROR = "COMPILATION ERROR";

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
			try {
				// API testinin kalan tekrarları breakExpectations içindedir.
				ExamResult problem = runHealthy(name, gap instanceof RuleGap ? 1 : RUNS);
				return problem != null ? problem
						: switch (gap) {
							case CodeGap each -> breakCode(name, each);
							case RuleGap each -> breakExpectations(name, file, wrongValues);
						};
			} finally {
				remove(file, name);
			}
		} catch (IOException e) {
			throw new AgentException("Test projeye yazılamadı: " + name, e);
		}
	}

	// Hepsinde geçtiyse null.
	private ExamResult runHealthy(String name, int runs) throws IOException {
		for (int run = 1; run <= runs; run++) {
			// Eski rapor kalsaydı hiç çalışmayan test geçmiş görünürdü.
			Files.deleteIfExists(testReport(name));
			Result result = build.run(LIMIT, run == 1 ? "test" : "surefire:test", "-Dtest=" + name);
			ExamResult problem = problemOf(result, run, name);
			if (problem != null) {
				return problem;
			}
		}
		return null;
	}

	// Test geçtiyse null.
	private ExamResult problemOf(Result result, int run, String name) {
		if (!result.isFinished()) {
			return ExamResult.of(Outcome.UNSTABLE, "Test " + LIMIT.toMinutes() + " dakikada bitmedi");
		}
		if (!Files.exists(testReport(name))) {
			return withoutReport(result, name);
		}
		Element report = readReport(name);
		int skipped = Integer.parseInt(report.getAttribute("skipped"));
		if (result.exitCode() == 0) {
			return skipped == 0 ? null : ExamResult.of(Outcome.UNSTABLE, "Atlanan test var: " + skipped);
		}
		return run == 1 ? ExamResult.of(Outcome.FAILED, "Test bozulmamış kodda kırıldı.\n" + failures(report))
				: ExamResult.of(Outcome.UNSTABLE, "Test " + run + ". çalışmada kırıldı.\n" + failures(report));
	}

	private ExamResult withoutReport(Result result, String name) {
		List<String> compileErrors = result.output().lines().dropWhile(line -> !line.contains(COMPILE_ERROR)).skip(1)
				.takeWhile(line -> !line.contains("BUILD FAILURE")).filter(line -> !line.startsWith("[INFO]"))
				.map(line -> line.replace("[ERROR]", "").strip().replaceFirst("^\\S*/(?=" + name + "\\.java)", "")).toList();
		if (compileErrors.stream().anyMatch(line -> line.startsWith(name + ".java"))) {
			return ExamResult.of(Outcome.NOT_COMPILED, shorten(String.join("\n", compileErrors)));
		}
		// JUnit çalıştıramadığı testi (ör. abstract sınıftakini) sessizce atlar, Maven da bunu başarı sayar.
		if (result.exitCode() == 0) {
			return ExamResult.of(Outcome.REJECTED, "Sınıfta çalıştırılabilen test yok");
		}
		// Bozuk proje ya da ağ hatası LLM'in suçu değildir, ona geri verilseydi olmayan bir hatayı düzeltmeye çalışırdı.
		throw new AgentException("Maven test çalıştıramadı: " + errors(result));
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
			throw new AgentException("Mutasyon testi çalışmadı: " + errors(result));
		}
		List<Mutant> closed = closedBy(report, gap);
		return closed.isEmpty()
				? ExamResult.of(Outcome.USELESS, "Kod bozulunca test yine geçti. Yakalanması gereken bozmalar:\n" + gap.mutants()
						.stream().map(mutant -> "satır " + mutant.line() + ": " + mutant.change()).collect(Collectors.joining("\n")))
				: new ExamResult(Outcome.PASSED, RUNS + " kez geçti, " + gap.mutants().size() + " bozmanın " + closed.size()
						+ " tanesini yakaladı", closed);
	}

	// Testin tekrarları geçmeli, beklenen değerlerin bilerek yanlış yapıldığı kopyaların hepsi kırılmalıdır.
	private ExamResult breakExpectations(String name, Path file, WrongValues wrongValues) throws IOException {
		Files.writeString(file, wrongValues.code());
		Files.deleteIfExists(testReport(name));
		Result result = build.run(LIMIT, "test", "-Dtest=" + name);
		if (!result.isFinished()) {
			return ExamResult.of(Outcome.UNSTABLE, "Yanlış değer denemesi " + LIMIT.toMinutes() + " dakikada bitmedi");
		}
		if (!Files.exists(testReport(name))) {
			return ExamResult.of(Outcome.REJECTED, "Java denetimlerin beklenen değerini değiştiremedi, denetimleri daha sade yaz.\n"
					+ withoutReport(result, name).message());
		}
		Element report = readReport(name);
		NodeList cases = report.getElementsByTagName("testcase");
		Set<String> broken = new HashSet<>();
		Set<String> passed = new HashSet<>();
		for (int i = 0; i < cases.getLength(); i++) {
			Element each = (Element) cases.item(i);
			String method = methodOf(each);
			boolean isBroken = each.getElementsByTagName("failure").getLength() + each.getElementsByTagName("error").getLength() > 0;
			(isBroken ? broken : passed).add(method);
		}
		if (!passed.containsAll(wrongValues.repeats()) || wrongValues.repeats().stream().anyMatch(broken::contains)) {
			return ExamResult.of(Outcome.UNSTABLE, "Test aynı veritabanında yeniden çalışınca kırıldı. Kayıtların adı her çalışmada farklı "
					+ "olsun (newCode(), newEmail()).\n" + failures(report, wrongValues.repeats()::contains));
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

	private Path testReport(String name) {
		return project.resolve("target/surefire-reports/TEST-" + CodeCheck.PACKAGE + "." + name + ".xml");
	}

	// API testi ayar değiştiremez. Uygulama açılamadıysa (ör. Docker'a ulaşılamadı) kusur onun değildir, LLM düzeltemez.
	private Element readReport(String name) {
		Element report = Xml.read(testReport(name));
		NodeList errors = report.getElementsByTagName("error");
		for (int i = 0; i < errors.getLength(); i++) {
			Element error = (Element) errors.item(i);
			if (error.getAttribute("message").contains("ApplicationContext")) {
				String cause = error.getTextContent().lines().filter(line -> line.startsWith("Caused by: "))
						.reduce((first, last) -> last).orElse(error.getAttribute("message"));
				throw new AgentException("Uygulama test ortamında açılamadı: " + shorten(cause));
			}
		}
		return report;
	}

	// Parametreli testte ad "kaydederYanlis1(String)[2]" biçimindedir.
	private static String methodOf(Element testCase) {
		return testCase.getAttribute("name").split("[^\\p{L}\\p{N}_$]")[0];
	}

	private static String failures(Element report) {
		return failures(report, method -> true);
	}

	private static String failures(Element report, Predicate<String> methods) {
		List<String> lines = new ArrayList<>();
		for (String tag : List.of("failure", "error")) {
			NodeList problems = report.getElementsByTagName(tag);
			for (int i = 0; i < problems.getLength(); i++) {
				Element problem = (Element) problems.item(i);
				if (!methods.test(methodOf((Element) problem.getParentNode()))) {
					continue;
				}
				String message = problem.getAttribute("message").strip();
				lines.add(((Element) problem.getParentNode()).getAttribute("name") + ": " + problem.getAttribute("type") + " "
						+ message.replaceAll("\\R\\s*at [^\\r\\n]+\\([^\\r\\n]*", "").replaceAll("\\s*\\R\\s*", " "));
			}
		}
		return shorten(String.join("\n", lines));
	}

	private static String errors(Result result) {
		return shorten(result.output().lines().filter(line -> line.startsWith("[ERROR]")).collect(Collectors.joining("\n")));
	}

	private static String shorten(String text) {
		return text.length() <= MESSAGE_LIMIT ? text : text.substring(0, MESSAGE_LIMIT) + "…";
	}

	// Derlenmiş sınıf kalsaydı silinen test sonraki çalışmalarda yine çalışırdı.
	private void remove(Path file, String name) throws IOException {
		Files.deleteIfExists(file);
		Files.deleteIfExists(testReport(name));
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
