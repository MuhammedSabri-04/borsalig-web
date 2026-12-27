// P-13.11 – LLM'e testi onartır, sınavı geçene kadar en fazla 3 kez dener
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.repair.RepairResult.Step;
import com.muhammedsabri.agent.testwriter.CodeCheck;
import com.muhammedsabri.agent.testwriter.ProjectSources;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

public class TestRepairer {

	private static final int ATTEMPTS = 3;
	private static final int DIFF_LIMIT = 12_000;
	private static final int FAILURE_LIMIT = 1_500;

	private static final ToolSpecification REPAIR = ToolSpecification.builder().name("repair_test")
			.description("Test dosyasındaki değişiklikleri sınava gönderir").parameters(JsonObjectSchema.builder()
					.addProperty("edits", JsonArraySchema.builder().description("Değişikliklerin hepsi").items(JsonObjectSchema.builder()
							.addStringProperty("old", "Dosyadan aynen kopyalanan metin. Dosyada geçtiği her yerde değişir")
							.addStringProperty("new", "Yerine gelecek metin").required("old", "new").build()).build())
					.addStringProperty("explanation", "Ne değişti ve neden, 1-2 kısa Türkçe cümle").required("edits", "explanation").build())
			.build();
	private static final ToolSpecification CANNOT = ToolSpecification.builder().name("cannot_repair")
			.description("Testin bu kurallarla onarılamayacağını bildirir").parameters(JsonObjectSchema.builder()
					.addStringProperty("reason", "Neden, tek kısa Türkçe cümle").required("reason").build())
			.build();

	private final Requirements requirements;
	private final RuleChanges ruleChanges;
	private final ChangedCode changes;
	private final TestIdChanges ids;
	private final ProjectSources sources;
	private final ProjectSources testSources;
	private final LlmGateway llm;
	private final Function<Map<BrokenFile, String>, RepairResult> exam;

	public TestRepairer(Path project, Requirements requirements, RuleChanges ruleChanges, ChangedCode changes, TestIdChanges ids,
			LlmGateway llm, Function<Map<BrokenFile, String>, RepairResult> exam) {
		this.requirements = requirements;
		this.ruleChanges = ruleChanges;
		this.changes = changes;
		this.ids = ids;
		this.sources = new ProjectSources(project.resolve("src/main/java"));
		this.testSources = new ProjectSources(project.resolve(BrokenTestFinder.TESTS));
		this.llm = llm;
		this.exam = exam;
	}

	private record Proposal(List<Edit> edits, String explanation, String code) {
	}

	// Birlikte sınanacak dosyalar: biri onarılamazsa hiçbiri önerilmez.
	public List<Repair> repair(List<BrokenFile> files) {
		try {
			return tryRepair(files);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
			return failed(files, "LLM'e sorulamadı: " + e.getMessage());
		} catch (AgentException e) {
			// Bir dosyanın sınanamaması öbürlerinin sonucunu silmesin.
			return failed(files, "Sınav yapılamadı: " + e.getMessage());
		}
	}

	private List<Repair> tryRepair(List<BrokenFile> files) {
		Map<BrokenFile, Proposal> proposals = new LinkedHashMap<>();
		Map<BrokenFile, String> problems = new LinkedHashMap<>();
		for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
			for (BrokenFile file : files) {
				if (proposals.containsKey(file) && !problems.containsKey(file)) {
					continue;
				}
				List<ToolExecutionRequest> calls = ask(file, proposals.get(file), problems.get(file));
				if (!calls.isEmpty() && calls.getFirst().name().equals(CANNOT.name())) {
					return failed(files, "LLM " + file.name() + " için onarım bulamadı: "
							+ Json.parse(calls.getFirst().arguments()).path("reason").asText().strip());
				}
				Proposal proposal = proposalIn(calls, file);
				List<String> found = proposal.code() == null ? List.of(proposal.explanation()) : problemsOf(proposal.code(), file);
				proposals.put(file, proposal);
				if (found.isEmpty()) {
					problems.remove(file);
				} else {
					problems.put(file, String.join("\n", found));
				}
			}
			if (!problems.isEmpty()) {
				continue;
			}
			Map<BrokenFile, String> codes = new LinkedHashMap<>();
			files.forEach(file -> codes.put(file, proposals.get(file).code()));
			RepairResult result = exam.apply(codes);
			if (result.step() == Step.PASSED) {
				return files.stream().map(file -> new Repair(file, proposals.get(file).edits(), proposals.get(file).explanation(),
						codes.get(file), result.message(), false)).toList();
			}
			if (result.step() == Step.CODE_SUSPECT) {
				String reason = meaningOf(files) + Prompts.shorten(result.message(), FAILURE_LIMIT);
				return files.stream().map(file -> new Repair(file, List.of(), "", null, reason, true)).toList();
			}
			if (result.step() == Step.STOP) {
				return failed(files, Prompts.shorten(result.message(), FAILURE_LIMIT));
			}
			files.stream().filter(file -> result.problems().containsKey(file.file()))
					.forEach(file -> problems.put(file, result.problems().get(file.file())));
		}
		return failed(files, ATTEMPTS + " denemede onarılamadı: "
				+ Prompts.shorten(String.join("\n", problems.values()), FAILURE_LIMIT));
	}

	private static String meaningOf(List<BrokenFile> files) {
		return files.stream().allMatch(file -> file.state() == State.RULE_CHANGED)
				? "Kod yeni gereksinimi karşılamıyor olabilir. "
				: "Derleme düzeldi ama test kırılıyor, kod bozulmuş olabilir. ";
	}

	private static List<Repair> failed(List<BrokenFile> files, String reason) {
		return files.stream().map(file -> Repair.failed(file, reason)).toList();
	}

	private static List<String> problemsOf(String code, BrokenFile file) {
		List<String> problems = new ArrayList<>(ExpectationGuard.check(file.code(), code, CompileError.namesIn(file.errors()),
				file.rewrittenMethods()));
		// Çözülemeyen kod CodeCheck'e verilemez, denetçi onu zaten reddetti.
		if (problems.isEmpty()) {
			problems.addAll(CodeCheck.added(file.code(), code));
		}
		return problems;
	}

	// code null ise explanation neden uygulanamadığını söyler.
	private static Proposal proposalIn(List<ToolExecutionRequest> calls, BrokenFile file) {
		if (calls.isEmpty()) {
			return new Proposal(List.of(), "repair_test aracıyla değişiklik gönderilmedi", null);
		}
		JsonNode arguments = Json.parse(calls.getFirst().arguments());
		List<Edit> edits = new ArrayList<>();
		arguments.path("edits").forEach(each -> edits.add(new Edit(each.path("old").asText(), each.path("new").asText())));
		Edit.Applied applied = Edit.apply(file.code(), edits);
		return new Proposal(List.copyOf(edits), applied.code() == null ? applied.problem() : arguments.path("explanation").asText().strip(),
				applied.code());
	}

	private List<ToolExecutionRequest> ask(BrokenFile file, Proposal last, String problem) {
		String question = question(file);
		if (problem != null) {
			question += Prompts.failedRepair(last.edits().stream().map(each -> "eski: " + each.before() + "\nyeni: " + each.after())
					.collect(Collectors.joining("\n\n")), problem);
		}
		return llm.ask(file.state() == State.RULE_CHANGED ? Prompts.TEST_REWRITER : Prompts.TEST_REPAIRER, question, REPAIR, CANNOT)
				.toolExecutionRequests();
	}

	private String question(BrokenFile file) {
		String errors = file.errors().stream().map(CompileError::toString).collect(Collectors.joining("\n"));
		String rules = file.rewritten().stream().flatMap(each -> each.test().rules().stream()).distinct()
				.filter(ruleChanges.before()::containsKey).map(this::beforeAndAfter).collect(Collectors.joining("\n\n"));
		// Kodun verdiği sonuç yazılmaz: LLM beklentiyi gereksinimden değil ondan çıkarırdı.
		String tests = file.rewritten().stream().map(each -> each.test().method() + ": " + each.test().displayName())
				.collect(Collectors.joining("\n"));
		String diff = (file.type() == BrokenFile.Type.E2E ? ids.diff() + "\n" : "") + changes.diffStartingWith(areasOf(file));
		return Prompts.repair(file.name(), file.code(), rules, tests, errors, Prompts.shorten(diff, DIFF_LIMIT),
				sources.typesIn(CompileError.typesIn(file.errors())),
				file.rewritten().isEmpty() ? "" : testSources.typesIn(testSources.baseClassesOf(file.code())));
	}

	private static Set<String> areasOf(BrokenFile file) {
		String area = ChangedCode.areaOf(file.name());
		return area == null ? Set.of() : Set.of(area);
	}

	private String beforeAndAfter(String no) {
		return "Eski " + describe(ruleChanges.before().get(no)) + "\nYeni " + describe(requirements.find(no));
	}

	private static String describe(Requirement requirement) {
		return requirement + " | Yetki: " + requirement.access() + " | Kabul kriteri: " + requirement.criterion();
	}
}
