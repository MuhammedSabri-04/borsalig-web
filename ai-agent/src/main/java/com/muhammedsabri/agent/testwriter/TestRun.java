// P-13.9 – Bir test sınıfını Maven ile çalıştırır ve raporunu okur, P-13.11 – var olan testler için de
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

// className: paketiyle birlikte. selector: Maven'a verilen "-Dtest" değeri, sınıfın adı ya da "Sınıf#metot1+metot2".
public record TestRun(Path project, Build build, String className, String selector) {

	public static final Duration LIMIT = Duration.ofMinutes(3);
	private static final int MESSAGE_LIMIT = 1_500;
	private static final String COMPILE_ERROR = "COMPILATION ERROR";

	// Hepsinde geçtiyse null. firstGoal: "test" önce derler, "surefire:test" derlenmişi çalıştırır.
	public ExamResult healthy(int runs, String firstGoal) throws IOException {
		for (int run = 1; run <= runs; run++) {
			Map<TestRun, ExamResult> problem = together(List.of(this), run == 1 ? firstGoal : "surefire:test", run);
			if (!problem.isEmpty()) {
				return problem.get(this);
			}
		}
		return null;
	}

	// Birkaç sınıf tek Maven çalışmasında denenir, sadece sorunlu olanlar döner. run: kaçıncı tekrar.
	public static Map<TestRun, ExamResult> together(List<TestRun> all, String goal, int run) throws IOException {
		Result result = runAll(all, goal);
		Map<TestRun, ExamResult> problems = new LinkedHashMap<>();
		for (TestRun each : all) {
			ExamResult problem = each.problemOf(result, run);
			if (problem != null) {
				problems.put(each, problem);
			}
		}
		if (problems.isEmpty() && result.exitCode() != 0) {
			throw new AgentException("Maven hata verdi ama kırılan test yok: " + errors(result));
		}
		return problems;
	}

	Result run(String goal) throws IOException {
		return runAll(List.of(this), goal);
	}

	private static Result runAll(List<TestRun> all, String goal) throws IOException {
		// Eski rapor kalsaydı hiç çalışmayan test geçmiş görünürdü.
		for (TestRun each : all) {
			Files.deleteIfExists(each.reportFile());
		}
		return all.getFirst().build.run(LIMIT, goal, "-Dtest=" + all.stream().map(TestRun::selector).collect(Collectors.joining(",")));
	}

	// Test geçtiyse null.
	private ExamResult problemOf(Result result, int run) {
		if (!result.isFinished()) {
			return ExamResult.of(Outcome.UNSTABLE, "Test " + LIMIT.toMinutes() + " dakikada bitmedi");
		}
		if (!hasReport()) {
			return withoutReport(result);
		}
		Element report = report();
		int skipped = Integer.parseInt(report.getAttribute("skipped"));
		// Maven başka bir sınıf yüzünden hata vermiş olabilir, bu sınıfın raporuna bakılır.
		if (testCases(report).stream().noneMatch(TestRun::isBroken)) {
			return skipped == 0 ? null : ExamResult.of(Outcome.UNSTABLE, "Atlanan test var: " + skipped);
		}
		return run == 1 ? ExamResult.of(Outcome.FAILED, "Test bozulmamış kodda kırıldı.\n" + failures(report))
				: ExamResult.of(Outcome.UNSTABLE, "Test " + run + ". çalışmada kırıldı.\n" + failures(report));
	}

	ExamResult withoutReport(Result result) {
		String name = className.substring(className.lastIndexOf('.') + 1);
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

	public boolean hasReport() {
		return Files.exists(reportFile());
	}

	public Path reportFile() {
		return project.resolve("target/surefire-reports/TEST-" + className + ".xml");
	}

	// Uygulama açılamadıysa (ör. Docker'a ulaşılamadı) kusur testin değildir, LLM düzeltemez.
	public Element report() {
		Element report = Xml.read(reportFile());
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
	public static String methodOf(Element testCase) {
		return testCase.getAttribute("name").split("[^\\p{L}\\p{N}_$]", 2)[0];
	}

	public static boolean isBroken(Element testCase) {
		return testCase.getElementsByTagName("failure").getLength() + testCase.getElementsByTagName("error").getLength() > 0;
	}

	public static List<Element> testCases(Element report) {
		NodeList cases = report.getElementsByTagName("testcase");
		List<Element> all = new ArrayList<>();
		for (int i = 0; i < cases.getLength(); i++) {
			all.add((Element) cases.item(i));
		}
		return all;
	}

	private static String failures(Element report) {
		return failures(report, method -> true);
	}

	static String failures(Element report, Predicate<String> methods) {
		List<String> lines = new ArrayList<>();
		for (String tag : List.of("failure", "error")) {
			NodeList problems = report.getElementsByTagName(tag);
			for (int i = 0; i < problems.getLength(); i++) {
				Element problem = (Element) problems.item(i);
				Element testCase = (Element) problem.getParentNode();
				if (methods.test(methodOf(testCase))) {
					lines.add(testCase.getAttribute("name") + ": " + problem.getAttribute("type") + " " + messageOf(problem));
				}
			}
		}
		return shorten(String.join("\n", lines));
	}

	// Mockito, mesaja çağrının yerini de yazar ("at Sınıf.metot(...)"), onlar çıkarılır.
	public static String messageOf(Element problem) {
		// Selenium her hatanın sonuna Chrome'un ve Java'nın sürümünü yazar.
		return problem.getAttribute("message").replaceAll("(?s)\\RBuild info: .*", "").strip().replaceAll("\\R\\s*at [^\\r\\n]+\\([^\\r\\n]*", "")
				.replaceAll("\\s*\\R\\s*", " ");
	}

	public static String errors(Result result) {
		return shorten(result.output().lines().filter(line -> line.startsWith("[ERROR]")).collect(Collectors.joining("\n")));
	}

	private static String shorten(String text) {
		return text.length() <= MESSAGE_LIMIT ? text : text.substring(0, MESSAGE_LIMIT) + "…";
	}
}
