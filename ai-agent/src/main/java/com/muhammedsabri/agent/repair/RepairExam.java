// P-13.11 – Onarılan testin sınavı: P-13.9'daki sınavın var olan dosyaya uygulananı (NFR-CI-09, 10)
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
				RepairResult problem = compile(codes.keySet());
				for (BrokenFile file : codes.keySet()) {
					problem = problem == null ? healthy(file) : problem;
				}
				if (problem != null) {
					return problem;
				}
				List<String> proofs = new ArrayList<>();
				for (Map.Entry<BrokenFile, String> each : codes.entrySet()) {
					RepairResult result = breaks(each.getKey(), each.getValue());
					if (result.step() != RepairResult.Step.PASSED) {
						return result;
					}
					proofs.add(result.message());
				}
				return RepairResult.passed(RUNS + " kez geçti, " + String.join("; ", proofs));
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
	private RepairResult healthy(BrokenFile file) throws IOException {
		TestRun run = runOf(file, file.examined());
		ExamResult problem = run.healthy(RUNS, "surefire:test");
		if (problem == null) {
			return null;
		}
		// Rapordaki "failure" tutmayan beklentidir, "error" beklenmeyen bir hatadır (ör. eksik kurulmuş mock).
		return run.hasReport() && run.report().getElementsByTagName("failure").getLength() > 0
				// İlk satır sınavın kendi cümlesidir, kalanı kırılan testlerdir.
				? RepairResult.codeSuspect(file.name() + " " + problem.message().replaceFirst("^[^\\n]*\\n", ""))
				: RepairResult.retry(Map.of(file.file(), problem.message()));
	}

	private TestRun runOf(BrokenFile file, List<String> methods) {
		return new TestRun(project, build, file.className(), file.className() + "#" + String.join("+", methods));
	}

	private RepairResult breaks(BrokenFile file, String code) throws IOException {
		String target = file.type() == BrokenFile.Type.UNIT ? testedClass(file, code) : null;
		Set<String> killers = target == null ? null : killersOf(file, target);
		if (killers == null) {
			return breakExpectations(file, code);
		}
		List<String> useless = file.rewrittenMethods().stream().filter(method -> !killers.contains(method)).sorted().toList();
		if (useless.isEmpty() && !killers.isEmpty()) {
			return RepairResult.passed(target.substring(target.lastIndexOf('.') + 1) + " bozulunca " + killers.size() + " test kırıldı");
		}
		return useless.isEmpty() ? RepairResult.stop(file.name() + ": " + target + " bozulunca hiçbir test kırılmadı")
				: RepairResult.retry(Map.of(file.file(), "Kod bozulunca bu testler yine geçti: " + String.join(", ", useless)));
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

	// Her testin son beklentisi bilerek yanlış yapılır, hepsi kırılmalıdır.
	private RepairResult breakExpectations(BrokenFile file, String code) throws IOException {
		WrongValues wrong = WrongValues.last(code, file.examined());
		List<String> unchecked = file.rewrittenMethods().stream().filter(wrong.unchecked()::contains).sorted().toList();
		if (!unchecked.isEmpty()) {
			return RepairResult.retry(Map.of(file.file(), "Sonucu testin içinde denetle, assertThat(...), status() veya jsonPath(...) kullan: "
					+ String.join(", ", unchecked)));
		}
		if (wrong.checks().isEmpty()) {
			return RepairResult.stop(file.name() + ": beklenen değeri yanlış yapılabilen test yok, sınav tamamlanamadı");
		}
		Files.writeString(file.file(), wrong.code());
		if (build.run(TestRun.LIMIT, "test-compile").exitCode() != 0) {
			return RepairResult.stop(file.name() + ": beklenen değerler yanlış yapılınca dosya derlenmedi, sınav tamamlanamadı");
		}
		TestRun run = runOf(file, List.copyOf(wrong.checks().keySet()));
		run.healthy(1, "surefire:test");
		if (!run.hasReport()) {
			return RepairResult.stop(file.name() + ": yanlış değerlerle çalıştırılamadı, sınav tamamlanamadı");
		}
		Set<String> broken = TestRun.testCases(run.report()).stream().filter(TestRun::isBroken).map(TestRun::methodOf)
				.collect(Collectors.toSet());
		List<String> useless = wrong.checks().entrySet().stream().filter(each -> !broken.contains(each.getKey()))
				.map(each -> each.getKey() + ": " + each.getValue()).toList();
		if (useless.isEmpty()) {
			return RepairResult.passed(wrong.checks().size() + " testin beklenen değeri yanlış yapılınca hepsi kırıldı");
		}
		String message = "Beklenen değer yanlış yapılınca test yine geçti:\n" + String.join("\n", useless);
		return file.rewritten().isEmpty() ? RepairResult.stop(message) : RepairResult.retry(Map.of(file.file(), message));
	}
}
