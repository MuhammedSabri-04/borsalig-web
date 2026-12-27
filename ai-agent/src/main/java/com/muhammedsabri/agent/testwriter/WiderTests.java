// P-13.9 – Unit testlerin kaçırdığı bir bozmayı integration veya E2E testi zaten yakalıyor mu (PIT onları çalıştırmaz)
package com.muhammedsabri.agent.testwriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

class WiderTests {

	private static final int TESTS_LIMIT = 50_000;
	// Bundan kısa bir alıntı ("true") her testte bulunurdu.
	private static final int SHORTEST_CHECK = 10;

	private static final ToolSpecification CAUGHT = ToolSpecification.builder().name("report_caught")
			.description("Bu testlerin zaten yakaladığı bozmaları bildirir").parameters(JsonObjectSchema.builder()
					.addProperty("caught", JsonArraySchema.builder().items(JsonObjectSchema.builder()
							.addIntegerProperty("mutation", "Bozmanın listedeki numarası")
							.addStringProperty("test", "Yakalayan test, Sınıf#metot")
							.addStringProperty("check", "Kırılacak denetim, testin kodundan aynen")
							.required("mutation", "test", "check").build()).build()).required("caught").build())
			.build();

	private final Path sources;
	private final Requirements requirements;
	private final TestCatalog tests;
	private final LlmGateway llm;

	WiderTests(Path sources, Requirements requirements, TestCatalog tests, LlmGateway llm) {
		this.sources = sources;
		this.requirements = requirements;
		this.tests = tests;
		this.llm = llm;
	}

	// Bozmanın sırası → onu yakalayan test. Cevap alınamazsa ask gibi hata verir. LLM'in söylediği yetmez: test listede olmalı, denetim kodunda aynen geçmeli.
	Map<Integer, String> catching(CodeGap gap) {
		Map<Integer, String> caught = new TreeMap<>();
		Map<String, TestCase> given = testsOf(gap).stream()
				.collect(Collectors.toMap(WiderTests::nameOf, each -> each, (first, second) -> first));
		if (given.isEmpty()) {
			return caught;
		}
		List<ToolExecutionRequest> calls = llm.askCarefully(3, Prompts.WIDER_TESTS, question(gap), CAUGHT).toolExecutionRequests();
		if (calls.isEmpty()) {
			throw new RequestFailed("LLM sonucu araçla bildirmedi");
		}
		for (ToolExecutionRequest call : calls) {
			for (JsonNode each : Json.parse(call.arguments()).path("caught")) {
				int number = each.path("mutation").asInt() - 1;
				TestCase test = given.get(each.path("test").asText().strip());
				String check = squeeze(each.path("check").asText());
				if (number >= 0 && number < gap.mutants().size() && test != null && check.length() >= SHORTEST_CHECK
						&& squeeze(test.code()).contains(check)) {
					caught.put(number, nameOf(test));
				}
			}
		}
		return caught;
	}

	private String question(CodeGap gap) {
		Path file = sources.resolve(gap.className().replace('.', '/') + ".java");
		List<String> lines = read(file).lines().toList();
		// PIT lambda'ya "lambda$7" der. Bozulan satır hangi metottaysa o verilir.
		String methods = JavaSource.read(file).findAll(MethodDeclaration.class).stream()
				.filter(method -> gap.mutants().stream().anyMatch(mutant -> method.getRange().orElseThrow().begin.line <= mutant.line()
						&& mutant.line() <= method.getRange().orElseThrow().end.line))
				.map(MethodDeclaration::toString).collect(Collectors.joining("\n\n"));
		return Prompts.widerTests(IntStream.range(0, gap.mutants().size())
				.mapToObj(i -> i + 1 + ". " + gap.mutants().get(i).describe(lines)).collect(Collectors.joining("\n")),
				gap.simpleName() + "\n" + methods,
				testsOf(gap).stream().map(test -> "// " + nameOf(test) + "\n" + test.code()).collect(Collectors.joining("\n\n")));
	}

	// Alanın integration ve E2E testleri, sınıfla aynı adı taşıyanlar önce. Sınıra sığmayan test yarım verilmez, hiç verilmez.
	private List<TestCase> testsOf(CodeGap gap) {
		String area = ChangedCode.areaOf(gap.simpleName());
		Set<String> numbers = requirements.all().stream().filter(each -> each.area().equals(area)).map(Requirement::no)
				.collect(Collectors.toSet());
		String subject = gap.simpleName().replace("ServiceImpl", "");
		int[] left = { TESTS_LIMIT };
		return tests.tests().stream().filter(test -> test.rules().stream().anyMatch(numbers::contains))
				.filter(test -> isWider(test.file()))
				.sorted(Comparator.comparing((TestCase test) -> !test.className().startsWith(subject)))
				.filter(test -> {
					if (test.code().length() > left[0]) {
						return false;
					}
					left[0] -= test.code().length();
					return true;
				}).toList();
	}

	private static boolean isWider(Path file) {
		String path = file.toString().replace('\\', '/');
		return path.contains("/integration/") || path.contains("/e2e/")
				|| path.contains("/ai/") && TestWriter.API_TEST.matcher(read(file)).find();
	}

	private static String nameOf(TestCase test) {
		return test.className() + "#" + test.method();
	}

	private static String squeeze(String text) {
		return text.replaceAll("\\s+", "");
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AgentException("Dosya okunamadı: " + file, e);
		}
	}
}
