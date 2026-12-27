// P-13.11 – Kırılan testleri bulur ve tekrar çalıştırır, P-13.12 – E2E testlerini ve aynı numaralı diğer testleri de
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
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

	// tests: ayrılacak testler. others: sınırı aştığı için sadece adı yazılacaklar. untried: gereksinimi değişen ama denenmeyenler.
	// errors: derleme hataları, derlendiyse boş.
	public record Found(List<BrokenTest> tests, List<String> others, List<String> untried, List<CompileError> errors) {

		List<CompileError> errorsOf(Path project, Path file) {
			return errors.stream().filter(error -> project.resolve(error.file()).equals(file)).toList();
		}
	}

	static final String TESTS = "src/test/java";
	private static final String PAGES = "target/classes/static/index.html";
	private static final int LIMIT = 20;
	// Kırık bir E2E testi her çalışmada 10 saniye bekler.
	private static final int E2E_LIMIT = 5;
	private static final int REPEATS = 3;
	private static final Duration TIME_LIMIT = Duration.ofMinutes(5);
	private static final int MESSAGE_LIMIT = 600;
	private static final int LOG_LINES = 15;
	private static final int LINE_LIMIT = 300;
	private static final String OUR_CODE = "at com.muhammedsabri.";
	// Selenium'un hatasında: [data-testid='order-submit'] ya da sadece başı verilmişse [data-testid^='order-row-']
	private static final Pattern MISSING = Pattern.compile("\\[data-testid\\^?='([^']+)'");
	private static final int EVIDENCE_LIMIT = 1_500;
	private static final String NO_DOCKER = "Could not find a valid Docker environment";

	private final Path project;
	private final Build build;
	private final RuleChanges rules;
	private final TestIdChanges ids;

	public BrokenTestFinder(Path project, Build build, RuleChanges rules, TestIdChanges ids) {
		this.project = project.toAbsolutePath().normalize();
		this.build = build;
		this.rules = rules;
		this.ids = ids;
	}

	// evidence: kırılan E2E testlerinin adres ve konsol kayıtları.
	public Found find(Path reports, Path evidence) {
		// Tekrarlar aynı klasörlere yazar, raporlar ve kayıtlar bu yüzden önce okunur.
		List<Element> cases = casesIn(reports);
		Result compile = build.run(TIME_LIMIT, "test-compile");
		if (compile.exitCode() == 0) {
			TestCatalog catalog = TestCatalog.read(project.resolve(TESTS));
			List<BrokenTest> broken = failed(catalog, cases, evidence);
			return repeated(broken, notRun(catalog, broken, cases));
		}
		List<CompileError> errors = CompileError.in(compile.output());
		if (errors.isEmpty()) {
			throw new AgentException("Proje derlenemedi: " + TestRun.errors(compile));
		}
		return new Found(notCompiled(errors), List.of(), List.of(), errors);
	}

	private static List<Element> casesIn(Path reports) {
		if (!Files.isDirectory(reports)) {
			return List.of();
		}
		try (Stream<Path> files = Files.walk(reports)) {
			return files.filter(file -> file.getFileName().toString().matches("TEST-.*\\.xml")).sorted()
					.flatMap(file -> TestRun.testCases(Xml.read(file)).stream()).toList();
		} catch (IOException e) {
			throw new AgentException("Test raporları okunamadı: " + reports, e);
		}
	}

	private List<BrokenTest> failed(TestCatalog catalog, List<Element> cases, Path evidence) {
		Map<TestCase, BrokenTest> tests = new LinkedHashMap<>();
		for (Element each : cases.stream().filter(TestRun::isBroken).toList()) {
			String method = TestRun.methodOf(each);
			// Sınıf hiç başlayamadıysa (@BeforeAll) raporda metot adı yoktur, bütün testleri kırılmıştır.
			catalog.tests().stream().filter(test -> classNameOf(test.file()).equals(each.getAttribute("classname")))
					.filter(test -> test.method().equals(method) || method.isEmpty())
					.forEach(test -> tests.putIfAbsent(test, broken(test, each, evidence, false)));
		}
		return List.copyOf(tests.values());
	}

	private BrokenTest broken(TestCase test, Element testCase, Path evidence, boolean hasPassed) {
		String failure = failureOf(testCase);
		if (!isE2e(test)) {
			return new BrokenTest(test, Kind.FAILED, failure, logOf(testCase), hasPassed, Set.of());
		}
		Set<String> missing = missingIn(failure);
		// assertTrue(exists("…")) kırılınca hatada kimlik yazmaz, testin kodundakilere bakılır.
		Set<String> oldIds = missing.isEmpty() ? ids.renamedIn(test.code()).keySet() : missing.stream()
				.filter(id -> !ids.candidates(id).isEmpty()).collect(Collectors.toCollection(LinkedHashSet::new));
		// Başta durur: Selenium'un hatası uzundur, raporda sonu kesilir.
		String notes = (missing.isEmpty() ? oldIds : missing).stream().map(ids::describe).collect(Collectors.joining("\n"));
		Path page = evidence.resolve(test.className() + "-" + test.method() + ".txt");
		return new BrokenTest(test, Kind.FAILED, (notes.isEmpty() ? "" : notes + "\n") + failure,
				Files.exists(page) ? Prompts.shorten(read(page), EVIDENCE_LIMIT) : logOf(testCase), hasPassed, oldIds);
	}

	private static Set<String> missingIn(String failure) {
		return MISSING.matcher(failure).results().map(each -> each.group(1)).collect(Collectors.toCollection(LinkedHashSet::new));
	}

	// Aradığı kimlik kodda artık yok, tekrar çalıştırmak bunu değiştirmez.
	private boolean isCertain(BrokenTest broken) {
		return !broken.oldIds().isEmpty() || isE2e(broken.test()) && missingIn(broken.failure()).stream().anyMatch(ids::isDeleted);
	}

	private static boolean isE2e(TestCase test) {
		return BrokenFile.typeOf(test.file()) == BrokenFile.Type.E2E;
	}

	// Kırılan aşamadan sonrakiler hiç çalışmadı. Gereksinimi değişen testlerin hepsi tek PR'da onarılsın diye onlar da denenir.
	private List<TestCase> notRun(TestCatalog catalog, List<BrokenTest> broken, List<Element> cases) {
		Set<String> changed = broken.stream().flatMap(each -> each.test().rules().stream()).filter(rules.before()::containsKey)
				.collect(Collectors.toSet());
		Set<String> run = cases.stream().map(each -> each.getAttribute("classname") + "#" + TestRun.methodOf(each))
				.collect(Collectors.toSet());
		Set<TestCase> known = broken.stream().map(BrokenTest::test).collect(Collectors.toSet());
		return catalog.tests().stream().filter(test -> !Collections.disjoint(test.rules(), changed))
				.filter(test -> !known.contains(test) && !run.contains(classNameOf(test.file()) + "#" + test.method())).toList();
	}

	private Found repeated(List<BrokenTest> broken, List<TestCase> notRun) {
		List<BrokenTest> tests = new ArrayList<>();
		List<String> others = new ArrayList<>();
		List<String> untried = new ArrayList<>();
		Set<TestCase> left = new LinkedHashSet<>();
		for (BrokenTest each : broken) {
			if (isCertain(each)) {
				tests.add(each);
			} else if (canRepeat(each.test(), left)) {
				tests.add(each);
				left.add(each.test());
			} else {
				others.add(each.name());
			}
		}
		for (TestCase each : notRun) {
			if ((!isE2e(each) || hasPages(project)) && canRepeat(each, left)) {
				left.add(each);
			} else {
				untried.add(each.className() + "#" + each.method());
			}
		}
		if (!hasPages(project) && Stream.concat(left.stream(), tests.stream().map(BrokenTest::test)).anyMatch(BrokenTestFinder::isE2e)) {
			throw new AgentException("Sayfalar derlenmemiş, E2E testleri çalıştırılamaz: " + PAGES + " yok");
		}

		Set<TestCase> passed = new HashSet<>();
		Map<TestCase, Element> failures = new LinkedHashMap<>();
		for (int i = 0; i < REPEATS && !left.isEmpty(); i++) {
			run(left).forEach((test, cases) -> {
				cases.stream().filter(TestRun::isBroken).findFirst().ifPresent(each -> failures.putIfAbsent(test, each));
				if (hasPassed(cases)) {
					passed.add(test);
					left.remove(test);
				}
			});
		}
		List<BrokenTest> all = new ArrayList<>(tests.stream().map(each -> new BrokenTest(each.test(), each.kind(), each.failure(),
				each.log(), passed.contains(each.test()), each.oldIds())).toList());
		// İlk kez denenenlerden sadece kırılanlar.
		notRun.stream().filter(failures::containsKey).forEach(test -> all
				.add(broken(test, failures.get(test), project.resolve("target/e2e"), passed.contains(test))));
		return new Found(all, others, untried, List.of());
	}

	static boolean hasPages(Path project) {
		return Files.exists(project.resolve(PAGES));
	}

	private static boolean canRepeat(TestCase test, Set<TestCase> chosen) {
		return chosen.size() < LIMIT && (!isE2e(test) || chosen.stream().filter(BrokenTestFinder::isE2e).count() < E2E_LIMIT);
	}

	// Testlerin bu çalışmadaki sonuçları, parametreli testte birden çok. Raporu olmayan test yer almaz.
	private Map<TestCase, List<Element>> run(Set<TestCase> tests) {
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
		Map<TestCase, List<Element>> results = new LinkedHashMap<>();
		for (TestRun run : runs) {
			if (run.hasReport()) {
				List<Element> cases = TestRun.testCases(Xml.read(run.reportFile()));
				if (cases.stream().anyMatch(each -> each.getTextContent().contains(NO_DOCKER))) {
					throw new AgentException("Docker'a ulaşılamıyor, testler çalıştırılamadı");
				}
				byClass.get(run.className()).forEach(test -> results.put(test,
						cases.stream().filter(each -> TestRun.methodOf(each).equals(test.method())).toList()));
			}
		}
		return results;
	}

	// Parametreli testte bütün satırlar geçmelidir.
	private static boolean hasPassed(List<Element> cases) {
		return !cases.isEmpty() && cases.stream()
				.noneMatch(each -> TestRun.isBroken(each) || each.getElementsByTagName("skipped").getLength() > 0);
	}

	static String selector(String className, List<TestCase> tests) {
		return className + "#" + tests.stream().map(TestCase::method).distinct().collect(Collectors.joining("+"));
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
				broken.add(new BrokenTest(withoutMethod(file), Kind.MAIN_NOT_COMPILED, join(own), "", false, Set.of()));
			} else {
				testsWith(file, own).forEach((test, message) -> broken
						.add(new BrokenTest(test, Kind.TEST_NOT_COMPILED, message, "", false, Set.of())));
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
