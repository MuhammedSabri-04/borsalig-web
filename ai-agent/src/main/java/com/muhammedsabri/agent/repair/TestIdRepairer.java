// P-13.12 – Adı değişen data-testid'leri testlerde düzeltir: eşlemeyi LLM yapar, dosyayı Java değiştirir
package com.muhammedsabri.agent.repair;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.repair.RepairResult.Step;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

public record TestIdRepairer(TestIdChanges ids, Mask mask, LlmGateway llm, Function<Map<BrokenFile, String>, RepairResult> exam) {

	private static final int ATTEMPTS = 3;
	private static final int TESTS = 3;
	private static final int CODE_LIMIT = 2_500;
	private static final int DIFF_LIMIT = 12_000;
	private static final int FAILURE_LIMIT = 1_500;

	private static final ToolSpecification MATCH = ToolSpecification.builder().name("match_ids")
			.description("Eski kimliklerin her birinin yeni adını bildirir").parameters(JsonObjectSchema.builder()
					.addProperty("matches", JsonArraySchema.builder().description("Eski kimliklerin hepsi").items(JsonObjectSchema.builder()
							.addStringProperty("old", "Eski kimlik").addStringProperty("new", "Adaylardan biri").required("old", "new").build())
							.build())
					.addStringProperty("explanation", "Ne değişti, 1-2 kısa Türkçe cümle").required("matches", "explanation").build())
			.build();
	private static final ToolSpecification NO_MATCH = ToolSpecification.builder().name("no_match")
			.description("Adayların aynı eleman olmadığını, eski elemanın silindiğini bildirir").parameters(JsonObjectSchema.builder()
					.addStringProperty("reason", "Neden, tek kısa Türkçe cümle").required("reason").build())
			.build();

	// Kimliği kullanan bütün dosyalar birlikte değişir, birlikte sınanır.
	public List<Repair> repair(List<BrokenFile> files) {
		try {
			return tryRepair(files);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
			return failed(files, "LLM'e sorulamadı: " + e.getMessage());
		} catch (AgentException e) {
			return failed(files, "Sınav yapılamadı: " + e.getMessage());
		}
	}

	private List<Repair> tryRepair(List<BrokenFile> files) {
		Map<String, List<String>> candidates = new LinkedHashMap<>();
		files.forEach(file -> candidates.putAll(ids.renamedIn(file.code())));
		String problem = "";
		for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
			List<ToolExecutionRequest> calls = llm
					.ask(Prompts.ID_MATCHER, question(files, candidates) + (problem.isEmpty() ? "" : Prompts.failedMatch(problem)), MATCH, NO_MATCH)
					.toolExecutionRequests();
			if (calls.isEmpty()) {
				problem = "match_ids aracıyla eşleme gönderilmedi";
				continue;
			}
			JsonNode arguments = Json.parse(calls.getFirst().arguments());
			if (calls.getFirst().name().equals(NO_MATCH.name())) {
				return suspect(files, "LLM'e göre eleman silinmiş, adı değişmemiş: " + arguments.path("reason").asText().strip());
			}
			Map<String, String> names = new LinkedHashMap<>();
			arguments.path("matches").forEach(each -> names.put(each.path("old").asText(), each.path("new").asText()));
			problem = problemOf(names, candidates);
			if (!problem.isEmpty()) {
				continue;
			}
			Map<BrokenFile, String> codes = new LinkedHashMap<>();
			files.forEach(file -> codes.put(file, renamed(file.code(), names)));
			RepairResult result = exam.apply(codes);
			if (result.step() == Step.PASSED) {
				return files.stream().filter(file -> !editsIn(file, names).isEmpty()).map(file -> new Repair(file, editsIn(file, names), arguments.path("explanation").asText().strip(),
						codes.get(file), examOf(file, result), false)).toList();
			}
			if (result.step() == Step.STOP) {
				return failed(files, Prompts.shorten(result.message(), FAILURE_LIMIT));
			}
			problem = Prompts.shorten(result.message(), FAILURE_LIMIT);
			// Başka aday yoksa yeniden sormanın anlamı yoktur: kimlik doğru, sayfa beklendiği gibi değil.
			if (result.step() == Step.CODE_SUSPECT || candidates.values().stream().allMatch(each -> each.size() == 1)) {
				return suspect(files, "Kimlik düzeldi ama test kırılıyor, kod bozulmuş olabilir. " + problem);
			}
		}
		return failed(files, ATTEMPTS + " denemede eşleme bulunamadı: " + problem);
	}

	private static String examOf(BrokenFile file, RepairResult result) {
		return file.examined().isEmpty() ? "bu dosyanın kendi testi çalıştırılmadı, kimliği kullanan öbür dosyalar " + result.message()
				: result.message();
	}

	// Sorun yoksa boş.
	private static String problemOf(Map<String, String> names, Map<String, List<String>> candidates) {
		List<String> problems = new ArrayList<>();
		candidates.forEach((old, allowed) -> {
			if (!allowed.contains(names.get(old))) {
				problems.add(old + " için sadece şunlardan biri yazılabilir: " + String.join(", ", allowed));
			}
		});
		names.keySet().stream().filter(old -> !candidates.containsKey(old)).forEach(old -> problems.add(old + " sorulmadı"));
		if (problems.isEmpty() && new HashSet<>(names.values()).size() < names.size()) {
			problems.add("İki eski kimlik aynı yeni kimliğe eşlenemez");
		}
		return String.join("\n", problems);
	}

	// Hepsi aynı anda değişir: a → b ve b → c art arda yapılsaydı a da c olurdu.
	private static String renamed(String code, Map<String, String> names) {
		Pattern old = Pattern.compile("\"(" + names.keySet().stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")\"");
		return old.matcher(code).replaceAll(each -> Matcher.quoteReplacement('"' + names.get(each.group(1)) + '"'));
	}

	private static List<Edit> editsIn(BrokenFile file, Map<String, String> names) {
		return names.entrySet().stream().filter(each -> file.code().contains('"' + each.getKey() + '"'))
				.map(each -> new Edit('"' + each.getKey() + '"', '"' + each.getValue() + '"')).toList();
	}

	private static List<Repair> failed(List<BrokenFile> files, String reason) {
		return files.stream().map(file -> Repair.failed(file, reason)).toList();
	}

	private static List<Repair> suspect(List<BrokenFile> files, String reason) {
		return files.stream().map(file -> new Repair(file, List.of(), "", null, reason, true)).toList();
	}

	private String question(List<BrokenFile> files, Map<String, List<String>> candidates) {
		List<BrokenTest> tests = files.stream().flatMap(file -> file.outdated().stream()).limit(TESTS).toList();
		// Tarayıcının konsolunda token görünebilir.
		return mask.apply(Prompts.matchIds(candidates.entrySet().stream().map(each -> each.getKey() + " → " + String.join(" ya da ", each.getValue()))
				.collect(Collectors.joining("\n")), Prompts.shorten(ids.diff(), DIFF_LIMIT),
				tests.stream().map(each -> Prompts.shorten(each.test().code(), CODE_LIMIT)).collect(Collectors.joining("\n\n")),
				tests.stream().map(BrokenTest::log).filter(each -> !each.isEmpty()).distinct().collect(Collectors.joining("\n\n"))));
	}
}
