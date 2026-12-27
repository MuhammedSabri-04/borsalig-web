// P-13.11 – Onarılan testin sınavı: P-13.9'daki sınavın var olan dosyaya uygulananı (NFR-CI-09, 10), P-13.12 – E2E testinde de
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.testwriter.Build;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.ExamResult;
import com.muhammedsabri.agent.testwriter.TestRun;
import com.muhammedsabri.agent.testwriter.WrongValues;
import com.muhammedsabri.agent.testwriter.Xml;

public class RepairExam {

	private static final int RUNS = 3;
	private static final String PROJECT = "com.muhammedsabri.";
	// PIT'in test adı: "….[class:x.ATest]/[method:kaydeder()]", parametreli testte "[test-template:kaydeder(java.lang.String)]".
	private static final Pattern KILLER = Pattern.compile("\\[(?:method|test-template):([^(\\]]+)\\(");

	private final Path project;
	private final Build build;

	public RepairExam(Path project, Build build) {
		this.project = project.toAbsolutePath().normalize();
		this.build = build;
	}

	// codes: dosyaların onarılmış hâli. Derleme ya hep ya hiçtir, bu yüzden birlikte denenirler. Eski dosyalar her durumda geri konur.
	public RepairResult take(Map<BrokenFile, String> codes) {
		try {
			try {
				for (Map.Entry<BrokenFile, String> each : codes.entrySet()) {
					Files.writeString(each.getKey().file(), each.getValue());
				}
				// Test metodu olmayan ortak sınıf kendi başına çalışmaz, onu kullanan testlerle sınanır.
				List<BrokenFile> examined = codes.keySet().stream().filter(each -> !each.examined().isEmpty()).toList();
				if (examined.isEmpty()) {
					return RepairResult.stop("çalıştırılacak test yok, sınav yapılamadı");
				}
				RepairResult problem = compile(codes.keySet());
				problem = problem == null ? healthy(examined) : problem;
				return problem == null ? breaks(examined, codes) : problem;
			} finally {
				restore(codes.keySet());
			}
		} catch (IOException e) {
			throw new AgentException("Onarılan test projeye yazılamadı", e);
		}
	}

	private static void restore(Set<BrokenFile> files) throws IOException {
		IOException failure = null;
		for (BrokenFile each : files) {
			try {
				Files.writeString(each.file(), each.code());
			} catch (IOException e) {
				failure = e;
			}
		}
		if (failure != null) {
			throw failure;
		}
	}

	// Derlendiyse null.
	private RepairResult compile(Set<BrokenFile> files) {
		Result result = build.run(TestRun.LIMIT, "test-compile");
		if (result.exitCode() == 0) {
			return null;
		}
		List<CompileError> errors = CompileError.in(result.output());
		if (errors.isEmpty()) {
			throw new AgentException("Proje derlenemedi: " + TestRun.errors(result));
		}
		Map<Path, String> problems = new LinkedHashMap<>();
		for (BrokenFile file : files) {
			String own = errors.stream().filter(error -> project.resolve(error.file()).equals(file.file()))
					.map(CompileError::toString).collect(Collectors.joining("\n"));
			if (!own.isEmpty()) {
				problems.put(file.file(), "Derlenmedi:\n" + own);
			}
		}
		return problems.isEmpty() ? RepairResult.stop("Başka dosyalar da derlenmiyor: "
				+ errors.stream().map(CompileError::file).distinct().collect(Collectors.joining(", "))) : RepairResult.retry(problems);
	}

	// Hepsinde geçtiyse null.
	private RepairResult healthy(List<BrokenFile> files) throws IOException {
		Map<TestRun, BrokenFile> runs = new LinkedHashMap<>();
		files.forEach(file -> runs.put(runOf(file, file.examined()), file));
		for (int i = 1; i <= RUNS; i++) {
			// Tek Maven çalışmasında: E2E'de her çalışma uygulamayı yeniden açar.
			Map<TestRun, ExamResult> problems = TestRun.together(List.copyOf(runs.keySet()), "surefire:test", i);
			if (!problems.isEmpty()) {
				List<String> suspects = new ArrayList<>();
				Map<Path, String> retries = new LinkedHashMap<>();
				problems.forEach((run, problem) -> {
					if (run.hasReport() && isExpectationBroken(run.report())) {
						// İlk satır sınavın kendi cümlesidir, kalanı kırılan testlerdir.
						suspects.add(runs.get(run).name() + " " + problem.message().replaceFirst("^[^\\n]*\\n", ""));
					} else {
						retries.put(runs.get(run).file(), problem.message());
					}
				});
				return suspects.isEmpty() ? RepairResult.retry(retries) : RepairResult.codeSuspect(String.join("\n", suspects));
			}
		}
		return null;
	}

	// Rapordaki "failure" tutmayan beklentidir, "error" beklenmeyen bir hatadır (ör. eksik kurulmuş mock). Selenium yazıyı ya da sayfayı
	// beklerken süre dolarsa "error" verir ve o andakini yazar: Current text, Current url.
	private static boolean isExpectationBroken(Element report) {
		if (report.getElementsByTagName("failure").getLength() > 0) {
			return true;
		}
		NodeList errors = report.getElementsByTagName("error");
		for (int i = 0; i < errors.getLength(); i++) {
			if (((Element) errors.item(i)).getAttribute("message").matches("(?s).*Current (?:text|url): .*")) {
				return true;
			}
		}
		return false;
	}

	private TestRun runOf(BrokenFile file, List<String> methods) {
		return new TestRun(project, build, file.className(), file.className() + "#" + String.join("+", methods));
	}

	private RepairResult breaks(List<BrokenFile> files, Map<BrokenFile, String> codes) throws IOException {
		List<String> proofs = new ArrayList<>();
		List<BrokenFile> others = new ArrayList<>();
		for (BrokenFile file : files) {
			String target = file.type() == BrokenFile.Type.UNIT ? testedClass(file, codes.get(file)) : null;
			Set<String> killers = target == null ? null : killersOf(file, target);
			if (killers == null) {
				others.add(file);
				continue;
			}
			List<String> useless = file.rewrittenMethods().stream().filter(method -> !killers.contains(method)).sorted().toList();
			if (!useless.isEmpty()) {
				return RepairResult.retry(Map.of(file.file(), "Kod bozulunca bu testler yine geçti: " + String.join(", ", useless)));
			}
			if (killers.isEmpty()) {
				return RepairResult.stop(file.name() + ": " + target + " bozulunca hiçbir test kırılmadı");
			}
			proofs.add(target.substring(target.lastIndexOf('.') + 1) + " bozulunca " + killers.size() + " test kırıldı");
		}
		if (!others.isEmpty()) {
			RepairResult result = breakExpectations(others, codes);
			if (result.step() != RepairResult.Step.PASSED) {
				return result;
			}
			proofs.add(result.message());
		}
		return RepairResult.passed(RUNS + " kez geçti, " + String.join("; ", proofs));
	}

	// "MarketServiceImplSaveTest" → MarketServiceImpl. Test onu import etmiyorsa sadece adı benziyordur. Bulunamadıysa null.
	private static String testedClass(BrokenFile file, String code) {
		Set<String> imports = JavaSource.parse(code).getResult().orElseThrow().getImports().stream().map(each -> each.getNameAsString())
				.filter(each -> each.startsWith(PROJECT)).collect(Collectors.toSet());
		for (String name = file.name().replaceAll("Test$", ""); !name.isEmpty(); name = name.replaceAll("[A-Z]?[^A-Z]*$", "")) {
			String end = "." + name;
			var found = imports.stream().filter(each -> each.endsWith(end)).findFirst();
			if (found.isPresent()) {
				return found.get();
			}
		}
		return null;
	}

	// Sınıf satır satır bozulunca kırılan testler. PIT çalışamadıysa null, o zaman beklentiler yanlış yapılır.
	private Set<String> killersOf(BrokenFile file, String target) throws IOException {
		Path directory = project.resolve("target/onarim");
		Path report = directory.resolve("mutations.xml");
		Files.deleteIfExists(report);
		Result result = build.run(TestRun.LIMIT, "-Pmutasyon", "pitest:mutationCoverage", "-DtargetClasses=" + target,
				"-DtargetTests=" + file.className(), "-DincludedTestMethods=" + String.join(",", file.examined()),
				"-DfullMutationMatrix=true", "-DreportsDirectory=" + directory);
		if (result.exitCode() != 0 || !Files.exists(report)) {
			return null;
		}
		Set<String> killers = new HashSet<>();
		NodeList tests = Xml.read(report).getElementsByTagName("killingTests");
		for (int i = 0; i < tests.getLength(); i++) {
			KILLER.matcher(tests.item(i).getTextContent()).results().map((MatchResult each) -> each.group(1)).forEach(killers::add);
		}
		return killers;
	}

	// Her testin son beklentisi bilerek yanlış yapılır, hepsi kırılmalıdır. Dosyalar tek Maven çalışmasında denenir.
	private RepairResult breakExpectations(List<BrokenFile> files, Map<BrokenFile, String> codes) throws IOException {
		Map<BrokenFile, WrongValues> wrong = new LinkedHashMap<>();
		Map<Path, String> unchecked = new LinkedHashMap<>();
		for (BrokenFile file : files) {
			WrongValues values = WrongValues.last(codes.get(file), file.examined());
			wrong.put(file, values);
			List<String> methods = file.rewrittenMethods().stream().filter(values.unchecked()::contains).sorted().toList();
			if (!methods.isEmpty()) {
				unchecked.put(file.file(), "Sonucu testin içinde denetle, assertThat(...), status() veya jsonPath(...) kullan: "
						+ String.join(", ", methods));
			}
		}
		if (!unchecked.isEmpty()) {
			return RepairResult.retry(unchecked);
		}
		for (Map.Entry<BrokenFile, WrongValues> each : wrong.entrySet()) {
			if (each.getValue().checks().isEmpty()) {
				return RepairResult.stop(each.getKey().name() + ": beklenen değeri yanlış yapılabilen test yok, sınav tamamlanamadı");
			}
			Files.writeString(each.getKey().file(), each.getValue().code());
		}
		String names = files.stream().map(BrokenFile::name).collect(Collectors.joining(", "));
		if (build.run(TestRun.LIMIT, "test-compile").exitCode() != 0) {
			return RepairResult.stop(names + ": beklenen değerler yanlış yapılınca derlenmedi, sınav tamamlanamadı");
		}
		Map<BrokenFile, TestRun> runs = new LinkedHashMap<>();
		wrong.forEach((file, values) -> runs.put(file, runOf(file, List.copyOf(values.checks().keySet()))));
		TestRun.together(List.copyOf(runs.values()), "surefire:test", 1);
		Map<Path, String> useless = new LinkedHashMap<>();
		for (Map.Entry<BrokenFile, TestRun> each : runs.entrySet()) {
			if (!each.getValue().hasReport()) {
				return RepairResult.stop(each.getKey().name() + ": yanlış değerlerle çalıştırılamadı, sınav tamamlanamadı");
			}
			Set<String> broken = TestRun.testCases(each.getValue().report()).stream().filter(TestRun::isBroken).map(TestRun::methodOf)
					.collect(Collectors.toSet());
			String passing = wrong.get(each.getKey()).checks().entrySet().stream().filter(check -> !broken.contains(check.getKey()))
					.map(check -> check.getKey() + ": " + check.getValue()).collect(Collectors.joining("\n"));
			if (!passing.isEmpty()) {
				useless.put(each.getKey().file(), "Beklenen değer yanlış yapılınca test yine geçti:\n" + passing);
			}
		}
		if (useless.isEmpty()) {
			return RepairResult.passed(wrong.values().stream().mapToInt(each -> each.checks().size()).sum()
					+ " testin beklenen değeri yanlış yapılınca hepsi kırıldı");
		}
		// Yeniden yazılmayan testin beklentisini LLM değiştiremez, yeniden sormanın faydası yoktur.
		return files.stream().anyMatch(file -> useless.containsKey(file.file()) && file.rewritten().isEmpty())
				? RepairResult.stop(String.join("\n", useless.values())) : RepairResult.retry(useless);
	}
}
