// P-13.9 – Bir boşluk için LLM'e test yazdırır, sınavı geçene kadar en fazla 3 kez dener
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.nodeTypes.NodeWithModifiers;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.testwriter.ExamResult.Outcome;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

public class TestWriter {

	private static final int ATTEMPTS = 3;
	private static final int CLASS_LIMIT = 20_000;
	private static final int TYPE_LIMIT = 3_000;
	private static final int TYPES_LIMIT = 30_000;
	private static final int EXAMPLE_LIMIT = 7_000;
	private static final int EXISTING_LIMIT = 4_000;
	private static final String PROJECT = "com.muhammedsabri.";
	private static final String UNIT_TESTS = "src/test/java/com/muhammedsabri/unit/service";
	private static final String SUPPORT = "src/test/java/com/muhammedsabri/support";
	private static final List<String> API_BASES = List.of("TradingIntegrationTest.java", "AuthIntegrationTest.java", "TestData.java");
	static final Pattern API_TEST = Pattern.compile("extends (Trading|Auth)IntegrationTest\\b");

	private static final Pattern CODE_BLOCK = Pattern.compile("```(?:java)?\\s*\\R(.*?)```", Pattern.DOTALL);

	private static final ToolSpecification WRITE = ToolSpecification.builder().name("write_test")
			.description("Yazdığın test sınıfını sınava gönderir").parameters(JsonObjectSchema.builder()
					.addStringProperty("code", "Java dosyasının tamamı: package, import'lar ve sınıf").required("code").build())
			.build();
	private static final ToolSpecification SKIP = ToolSpecification.builder().name("skip_gap")
			.description("Bu boşluk için test yazmaya değmediğini bildirir").parameters(JsonObjectSchema.builder()
					.addStringProperty("reason", "Neden, tek kısa Türkçe cümle").required("reason").build())
			.build();

	private final Path project;
	private final Path sources;
	private final Requirements requirements;
	private final TestCatalog tests;
	private final LlmGateway llm;
	private final WiderTests widerTests;
	private final BiFunction<String, Gap, ExamResult> exam;

	public TestWriter(Path project, Requirements requirements, TestCatalog tests, LlmGateway llm,
			BiFunction<String, Gap, ExamResult> exam) {
		this.project = project;
		this.sources = project.resolve("src/main/java");
		this.requirements = requirements;
		this.tests = tests;
		this.llm = llm;
		this.widerTests = new WiderTests(sources, requirements, tests, llm);
		this.exam = exam;
	}

	public WrittenTest write(Gap gap) {
		if (!(gap instanceof CodeGap inCode)) {
			return writeFor(gap, null);
		}
		Map<Integer, String> caught;
		try {
			caught = widerTests.catching(inCode);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
			return writeFor(gap, "integration testleriyle karşılaştırılamadı: " + e.getMessage());
		}
		CodeGap left = inCode.without(caught.keySet());
		if (left.mutants().isEmpty()) {
			return new WrittenTest(gap, freeName(gap), null, List.of(), "Zaten deneniyor: "
					+ caught.values().stream().distinct().collect(Collectors.joining(", ")), true);
		}
		return writeFor(left, null);
	}

	// warning: geçen testin yanına yazılacak not, yoksa null.
	private WrittenTest writeFor(Gap gap, String warning) {
		String name = freeName(gap);
		String rules = gap instanceof RuleGap ? Prompts.API_TEST_WRITER : Prompts.TEST_WRITER;
		String question = switch (gap) {
			case CodeGap each -> question(each, name);
			case RuleGap each -> question(each, name);
		};
		List<ExamResult> attempts = new ArrayList<>();
		String lastCode = "";
		String lastTry = "";
		while (attempts.size() < ATTEMPTS) {
			AiMessage answer;
			try {
				// Her deneme kendi başına bir sorudur: model o arada değişirse yedek de aynı bilgiyi görür.
				answer = llm.ask(rules, question + lastTry, WRITE, SKIP);
			} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
				return notWritten(gap, name, attempts, "LLM'e sorulamadı: " + e.getMessage());
			}
			List<ToolExecutionRequest> calls = answer.toolExecutionRequests();
			if (!calls.isEmpty() && calls.getFirst().name().equals(SKIP.name())) {
				return new WrittenTest(gap, name, null, attempts, argument(calls, "reason"), true);
			}
			String code = calls.isEmpty() ? codeIn(answer.text()) : argument(calls, "code");
			if (!code.isEmpty() && code.equals(lastCode)) {
				return notWritten(gap, name, attempts, "LLM elenen testi değiştirmeden yeniden gönderdi");
			}
			ExamResult result = examine(code, name, gap);
			attempts.add(result);
			if (result.isPassed()) {
				return new WrittenTest(gap, name, "// P-13.9 – AI ajanı yazdı: " + oneLine(gap.closedBy(result)) + "\n" + code, attempts,
						warning, false);
			}
			lastCode = code;
			lastTry = Prompts.failedTest(code, result.message(), advice(result));
		}
		return notWritten(gap, name, attempts, ATTEMPTS + " denemede sınavı geçen test yazılamadı");
	}

	private static WrittenTest notWritten(Gap gap, String name, List<ExamResult> attempts, String note) {
		return new WrittenTest(gap, name, null, attempts, note, false);
	}

	// Metni LLM yazmış olabilir ve bu satır sınavdan sonra eklenir. Satır sonu ya da \\u000a, yorumun arkasına denetlenmemiş kod
	// ekletirdi.
	private static String oneLine(String text) {
		return text.replaceAll("[\\\\\\s]+", " ").strip();
	}

	private ExamResult examine(String code, String name, Gap gap) {
		if (code.isEmpty()) {
			return ExamResult.of(Outcome.REJECTED, "write_test aracıyla kod gönderilmedi");
		}
		if (!code.contains("class " + name + " ")) {
			return ExamResult.of(Outcome.REJECTED, "Sınıfın adı " + name + " olmalı");
		}
		return exam.apply(code, gap);
	}

	private static String advice(ExamResult result) {
		return result.outcome() == Outcome.FAILED
				? "Testi kodun bugünkü sonucuna uydurma. Kırılan beklenti bir gereksinimde açıkça yazıyorsa aynı kodu değiştirmeden "
						+ "yeniden gönder. Hiçbir gereksinimde yazmıyorsa o denetimi çıkar. Beklenen ve gelen aynı sayının iki "
						+ "yazımıysa (2.00 ve 2.0) karşılaştırmayı düzelt. Mock'lar eksikse tamamla."
				: "Nedeni düzelt ve sınıfın tamamını yeniden gönder.";
	}

	// Yedek model aracı çağırmak yerine kodu bazen cevabın metnine yazıyor.
	private static String codeIn(String text) {
		Matcher block = CODE_BLOCK.matcher(text == null ? "" : text);
		return block.find() ? block.group(1).strip() : "";
	}

	private static String argument(List<ToolExecutionRequest> calls, String name) {
		return Json.parse(calls.getFirst().arguments()).path(name).asText().strip();
	}

	// "SectorServiceImplSaveTest". Aynı boşluk için daha önce test eklendiyse sonuna sayı gelir.
	private String freeName(Gap gap) {
		String base = gap.testName();
		Path folder = project.resolve("src/test/java").resolve(CodeCheck.PACKAGE.replace('.', '/'));
		String name = base + "Test";
		for (int i = 2; Files.exists(folder.resolve(name + ".java")); i++) {
			name = base + i + "Test";
		}
		return name;
	}

	private String question(CodeGap gap, String name) {
		Path file = fileOf(gap.className());
		List<String> lines = read(file).lines().toList();
		String mutants = gap.mutants().stream().map(mutant -> "- " + mutant.describe(lines)).collect(Collectors.joining("\n"));
		Path example = exampleFor(gap);
		return Prompts.gap(name, "Metot: " + gap.method() + "\n" + mutants, Prompts.shorten(withoutImports(file), CLASS_LIMIT),
				typesIn(projectImports(file)), requirementsOf(gap), example.getFileName().toString(),
				Prompts.shorten(read(example), EXAMPLE_LIMIT));
	}

	private String question(RuleGap gap, String name) {
		Requirement requirement = requirements.find(gap.requirement());
		List<TestCase> existing = tests.of(gap.requirement());
		List<Path> controllers = controllersOf(requirement.area());
		Set<String> types = new TreeSet<>(Set.of(PROJECT + "exception.MessageType"));
		controllers.forEach(file -> projectImports(file).stream().filter(type -> type.startsWith(PROJECT + "dto."))
				.forEach(types::add));
		Path example = apiExampleFor(requirement);
		return Prompts.ruleGap(name, requirement + "\nYetki: " + requirement.access() + "\nKabul kriteri: " + requirement.criterion(),
				gap.quote() + (gap.missing().isEmpty() ? "" : "\n" + gap.missing()),
				existing.stream().map(test -> "- " + test.className() + "#" + test.method() + ": " + test.displayName())
						.collect(Collectors.joining("\n")),
				Prompts.shorten(existing.stream().map(TestCase::code).collect(Collectors.joining("\n\n")), EXISTING_LIMIT),
				controllers.stream().map(TestWriter::withoutImports).collect(Collectors.joining("\n\n")), typesIn(types),
				API_BASES.stream().map(each -> project.resolve(SUPPORT).resolve(each)).map(TestWriter::outline)
						.collect(Collectors.joining("\n\n")),
				example.getFileName().toString(), Prompts.shorten(read(example), EXAMPLE_LIMIT));
	}

	private List<Path> controllersOf(String area) {
		return filesIn(sources.resolve("com/muhammedsabri/controller/impl")).stream()
				.filter(file -> area.equals(ChangedCode.areaOf(file.getFileName().toString()))).toList();
	}

	// Temel sınıfın dışarıya açık alanları ve metotları, gövdesiz: LLM'e ne çağırabileceği yeter.
	private static String outline(Path file) {
		TypeDeclaration<?> type = JavaSource.read(file).getType(0);
		return "class " + type.getNameAsString() + "\n" + type.getMembers().stream()
				.filter(member -> member instanceof NodeWithModifiers<?> each && !each.hasModifier(Modifier.Keyword.PRIVATE)
						&& (each.hasModifier(Modifier.Keyword.PROTECTED) || each.hasModifier(Modifier.Keyword.PUBLIC)))
				.filter(member -> !(member instanceof ConstructorDeclaration)).map(member -> {
					if (member instanceof MethodDeclaration method) {
						method.removeBody();
					}
					return member.toString();
				}).collect(Collectors.joining("\n"));
	}

	// Bu gereksinimi en çok deneyen API testi, yoksa aynı alandan en kısası.
	private Path apiExampleFor(Requirement requirement) {
		return tests.tests().stream().map(TestCase::file).distinct().filter(file -> API_TEST.matcher(read(file)).find())
				.min(Comparator.comparingLong((Path file) -> -tests.of(requirement.no()).stream()
						.filter(test -> test.file().equals(file)).count())
						.thenComparing(file -> !requirement.area().equals(ChangedCode.areaOf(file.getFileName().toString())))
						.thenComparingInt(file -> read(file).length()).thenComparing(Path::toString))
				.orElseThrow(() -> new AgentException("Örnek API testi bulunamadı"));
	}

	// LLM bunları görmezse olmayan metotlar ve kurucular uydurur.
	private String typesIn(Set<String> classNames) {
		return Prompts.shorten(classNames.stream().map(this::fileOf).filter(Files::exists)
				.map(each -> Prompts.shorten(withoutImports(each), TYPE_LIMIT)).collect(Collectors.joining("\n\n")), TYPES_LIMIT);
	}

	private static Set<String> projectImports(Path file) {
		return JavaSource.read(file).getImports().stream().filter(each -> !each.isStatic() && !each.isAsterisk())
				.map(ImportDeclaration::getNameAsString).filter(name -> name.startsWith(PROJECT))
				.collect(Collectors.toCollection(TreeSet::new));
	}

	private String requirementsOf(CodeGap gap) {
		String area = ChangedCode.areaOf(gap.simpleName());
		return requirements.all().stream().filter(each -> each.area().equals(area))
				.map(each -> each + ": " + each.criterion()).collect(Collectors.joining("\n"));
	}

	// Sınıfın kendi testi, yoksa ona en çok benzeyen servisinki: aynı proje sınıflarını kullanan test, LLM'e onların nasıl
	// kurulup denetlendiğini gösterir.
	private Path exampleFor(CodeGap gap) {
		Path unitTests = project.resolve(UNIT_TESTS);
		Path own = unitTests.resolve(gap.simpleName() + "Test.java");
		if (Files.exists(own)) {
			return own;
		}
		Set<String> used = projectImports(fileOf(gap.className()));
		return filesIn(unitTests).stream()
				.filter(file -> file.toString().endsWith("ServiceImplTest.java") && read(file).contains("@InjectMocks"))
				.min(Comparator.comparingLong((Path file) -> -projectImports(file).stream().filter(used::contains).count())
						.thenComparingInt(file -> read(file).length()).thenComparing(Path::toString))
				.orElseThrow(() -> new AgentException("Örnek unit testi bulunamadı: " + unitTests));
	}

	private static List<Path> filesIn(Path folder) {
		try (Stream<Path> files = Files.list(folder)) {
			return files.sorted().toList();
		} catch (IOException e) {
			throw new AgentException("Klasör okunamadı: " + folder, e);
		}
	}

	private Path fileOf(String className) {
		return sources.resolve(className.replace('.', '/') + ".java");
	}

	private static String withoutImports(Path file) {
		return read(file).lines().filter(line -> !line.startsWith("import ") && !line.startsWith("//") && !line.isBlank())
				.collect(Collectors.joining("\n"));
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AgentException("Dosya okunamadı: " + file, e);
		}
	}
}
