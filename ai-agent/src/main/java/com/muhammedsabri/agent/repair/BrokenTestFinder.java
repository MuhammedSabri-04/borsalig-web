// P-13.11 – Kırılan testleri bulur ve tekrar çalıştırır
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.repair.BrokenTest.Kind;
import com.muhammedsabri.agent.testwriter.Build;
import com.muhammedsabri.agent.testwriter.Build.Result;
import com.muhammedsabri.agent.testwriter.TestRun;
import com.muhammedsabri.agent.testwriter.Xml;

public class BrokenTestFinder {

	// tests: ayrılacak testler. others: sınırı aştığı için sadece adı yazılacaklar. errors: derleme hataları, derlendiyse boş.
	public record Found(List<BrokenTest> tests, List<String> others, List<CompileError> errors) {

		List<CompileError> errorsOf(Path project, Path file) {
			return errors.stream().filter(error -> project.resolve(error.file()).equals(file)).toList();
		}
	}

	static final String TESTS = "src/test/java";
	private static final int LIMIT = 20;
	private static final int REPEATS = 3;
	private static final Duration TIME_LIMIT = Duration.ofMinutes(5);
	private static final int MESSAGE_LIMIT = 600;
	private static final int LOG_LINES = 15;
	private static final int LINE_LIMIT = 300;
	private static final String OUR_CODE = "at com.muhammedsabri.";
	private static final String NO_DOCKER = "Could not find a valid Docker environment";

	private final Path project;
	private final Build build;

	public BrokenTestFinder(Path project, Build build) {
		this.project = project.toAbsolutePath().normalize();
		this.build = build;
	}

	public Found find(Path reports) {
		// Tekrarlar aynı klasöre yazar, raporlar bu yüzden önce okunur.
		List<Element> broken = brokenIn(reports);
		Result compile = build.run(TIME_LIMIT, "test-compile");
		if (compile.exitCode() == 0) {
			return repeated(failed(broken));
		}
		List<CompileError> errors = CompileError.in(compile.output());
		if (errors.isEmpty()) {
			throw new AgentException("Proje derlenemedi: " + TestRun.errors(compile));
		}
		return new Found(notCompiled(errors), List.of(), errors);
	}

	private static List<Element> brokenIn(Path reports) {
		if (!Files.isDirectory(reports)) {
			return List.of();
		}
		try (Stream<Path> files = Files.walk(reports)) {
			return files.filter(file -> file.getFileName().toString().matches("TEST-.*\\.xml")).sorted()
					.flatMap(file -> TestRun.testCases(Xml.read(file)).stream()).filter(TestRun::isBroken).toList();
		} catch (IOException e) {
			throw new AgentException("Test raporları okunamadı: " + reports, e);
		}
	}

	private List<BrokenTest> failed(List<Element> broken) {
		TestCatalog catalog = TestCatalog.read(project.resolve(TESTS));
		Map<TestCase, BrokenTest> tests = new LinkedHashMap<>();
		for (Element each : broken) {
			String method = TestRun.methodOf(each);
			// Sınıf hiç başlayamadıysa (@BeforeAll) raporda metot adı yoktur, bütün testleri kırılmıştır.
			catalog.tests().stream().filter(test -> classNameOf(test.file()).equals(each.getAttribute("classname")))
					.filter(test -> test.method().equals(method) || method.isEmpty())
					.forEach(test -> tests.putIfAbsent(test, new BrokenTest(test, Kind.FAILED, failureOf(each), logOf(each), false)));
		}
		return List.copyOf(tests.values());
	}

	private Found repeated(List<BrokenTest> broken) {
		Found found = limited(broken);
		if (found.tests().isEmpty()) {
			return found;
		}
		Set<TestCase> left = found.tests().stream().map(BrokenTest::test).collect(Collectors.toCollection(LinkedHashSet::new));
		for (int i = 0; i < REPEATS && !left.isEmpty(); i++) {
			left.removeAll(passing(left));
		}
		return new Found(found.tests().stream().map(each -> new BrokenTest(each.test(), each.kind(), each.failure(), each.log(),
				!left.contains(each.test()))).toList(), found.others(), List.of());
	}

	// Bu çalışmada geçenler.
	private Set<TestCase> passing(Set<TestCase> tests) {
		Map<String, List<TestCase>> byClass = tests.stream()
				.collect(Collectors.groupingBy(test -> classNameOf(test.file()), LinkedHashMap::new, Collectors.toList()));
		String selector = byClass.entrySet().stream().map(each -> selector(each.getKey(), each.getValue()))
				.collect(Collectors.joining(","));
		List<TestRun> runs = byClass.keySet().stream().map(name -> new TestRun(project, build, name, name)).toList();
		try {
			for (TestRun run : runs) {
				Files.deleteIfExists(run.reportFile());
			}
		} catch (IOException e) {
			throw new AgentException("Eski rapor silinemedi", e);
		}
		Result result = build.run(TIME_LIMIT, "surefire:test", "-Dtest=" + selector);
		if (result.isFinished() && runs.stream().noneMatch(TestRun::hasReport)) {
			throw new AgentException("Kırılan testler yeniden çalıştırılamadı: " + TestRun.errors(result));
		}
		Set<TestCase> passing = new HashSet<>();
		for (TestRun run : runs) {
			if (run.hasReport()) {
				List<Element> cases = TestRun.testCases(Xml.read(run.reportFile()));
				if (cases.stream().anyMatch(each -> each.getTextContent().contains(NO_DOCKER))) {
					throw new AgentException("Docker'a ulaşılamıyor, testler çalıştırılamadı");
				}
				byClass.get(run.className()).stream().filter(test -> hasPassed(test, cases)).forEach(passing::add);
			}
		}
		return passing;
	}

	// Parametreli testte bütün satırlar geçmelidir.
	private static boolean hasPassed(TestCase test, List<Element> cases) {
		List<Element> own = cases.stream().filter(each -> TestRun.methodOf(each).equals(test.method())).toList();
		return !own.isEmpty() && own.stream()
				.noneMatch(each -> TestRun.isBroken(each) || each.getElementsByTagName("skipped").getLength() > 0);
	}

	static String selector(String className, List<TestCase> tests) {
		return className + "#" + tests.stream().map(TestCase::method).distinct().collect(Collectors.joining("+"));
	}

	private static Found limited(List<BrokenTest> all) {
		return new Found(List.copyOf(all.subList(0, Math.min(LIMIT, all.size()))),
				all.stream().skip(LIMIT).map(BrokenTest::name).toList(), List.of());
	}

	// src/main derlenmiyorsa testlerin durumu bilinemez, sadece o hatalar yazılır.
	private List<BrokenTest> notCompiled(List<CompileError> errors) {
		boolean isMain = errors.stream().anyMatch(CompileError::isInMain);
		Map<String, List<CompileError>> byFile = errors.stream().filter(error -> error.isInMain() == isMain)
				.collect(Collectors.groupingBy(CompileError::file, LinkedHashMap::new, Collectors.toList()));
		List<BrokenTest> broken = new ArrayList<>();
		byFile.forEach((name, own) -> {
			Path file = project.resolve(name);
			if (isMain) {
				broken.add(new BrokenTest(withoutMethod(file), Kind.MAIN_NOT_COMPILED, join(own), "", false));
			} else {
				testsWith(file, own).forEach((test, message) -> broken
						.add(new BrokenTest(test, Kind.TEST_NOT_COMPILED, message, "", false)));
			}
		});
		return broken;
	}

	// Hata bir test metodunun içindeyse o test, dışındaysa (import, alan, yardımcı metot) sınıfın bütün testleri.
	private static Map<TestCase, String> testsWith(Path file, List<CompileError> errors) {
		CompilationUnit unit = JavaSource.parse(read(file)).getResult().orElse(null);
		List<TestCase> all = unit == null ? List.of() : TestCatalog.testsIn(file, unit);
		if (all.isEmpty()) {
			return Map.of(withoutMethod(file), join(errors));
		}
		Map<TestCase, List<CompileError>> byTest = new LinkedHashMap<>();
		List<MethodDeclaration> methods = TestCatalog.testMethodsIn(unit);
		for (CompileError error : errors) {
			List<TestCase> own = all.stream().filter(test -> contains(methods.get(all.indexOf(test)), error.line())).toList();
			(own.isEmpty() ? all : own).forEach(test -> byTest.computeIfAbsent(test, key -> new ArrayList<>()).add(error));
		}
		Map<TestCase, String> messages = new LinkedHashMap<>();
		byTest.forEach((test, own) -> messages.put(test, join(own)));
		return messages;
	}

	private static boolean contains(MethodDeclaration method, int line) {
		return method.getRange().filter(range -> range.begin.line <= line && line <= range.end.line).isPresent();
	}

	private static TestCase withoutMethod(Path file) {
		return new TestCase(file, file.getFileName().toString().replace(".java", ""), "", "", Set.of(), "");
	}

	private static String join(List<CompileError> errors) {
		return Prompts.shorten(errors.stream().map(CompileError::toString).collect(Collectors.joining("\n")), MESSAGE_LIMIT);
	}

	private String classNameOf(Path file) {
		return classNameOf(project, file);
	}

	// Paketiyle birlikte.
	static String classNameOf(Path project, Path file) {
		return project.resolve(TESTS).relativize(file.toAbsolutePath().normalize()).toString().replaceAll("[/\\\\]", ".")
				.replaceAll("\\.java$", "");
	}

	// Hata cümlesi ve yığın izinden projenin satırları.
	private static String failureOf(Element testCase) {
		StringBuilder text = new StringBuilder();
		for (String tag : List.of("failure", "error")) {
			NodeList problems = testCase.getElementsByTagName(tag);
			for (int i = 0; i < problems.getLength(); i++) {
				Element problem = (Element) problems.item(i);
				String type = problem.getAttribute("type");
				text.append(type.substring(type.lastIndexOf('.') + 1)).append(": ")
						.append(Prompts.shorten(TestRun.messageOf(problem), MESSAGE_LIMIT)).append('\n');
				problem.getTextContent().lines().map(String::strip).filter(line -> line.startsWith(OUR_CODE)).distinct().limit(5)
						.forEach(line -> text.append(line).append('\n'));
			}
		}
		return text.toString().strip();
	}

	// API testi sadece "500 geldi" der, asıl hata uygulamanın logundadır.
	private static String logOf(Element testCase) {
		List<String> lines = new ArrayList<>();
		for (String tag : List.of("system-out", "system-err")) {
			NodeList texts = testCase.getElementsByTagName(tag);
			for (int i = 0; i < texts.getLength(); i++) {
				texts.item(i).getTextContent().lines()
						.filter(line -> line.contains(" ERROR ") || line.startsWith("Caused by: ")
								|| line.matches("[\\w.$]+(?:Exception|Error)\\b.*") || line.strip().startsWith(OUR_CODE))
						.map(line -> Prompts.shorten(line.strip(), LINE_LIMIT)).forEach(lines::add);
			}
		}
		return String.join("\n", lines.subList(0, Math.min(LOG_LINES, lines.size())));
	}

	static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AgentException("Dosya okunamadı: " + file, e);
		}
	}
}
