// P-13.5 – Keşfin hedeflerini seçer
package com.muhammedsabri.agent.explore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.ProviderSwitched;
import com.muhammedsabri.agent.scenario.ScenarioRunner;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

// Fikri LLM verir, son sözü Java söyler: uydurma numara elenir, eksik hedef tamamlanır, değişen kod mutlaka denenir.
public class GoalPlanner {

	static final int MIN_GOALS = 3;
	static final int MAX_GOALS = 5;

	private static final int LEAST_TESTED = 12;
	// Groq'un dakikalık 8.000 token sınırına sığsın.
	private static final int DIFF_LIMIT = 6_000;
	private static final int GOAL_DIFF_LIMIT = 2_000;
	private static final int ATTEMPT_LIMIT = 500;
	private static final String DEFAULT_ATTEMPT = "Kabul kriterindeki sınır değerlerini ve testlerin denemediği sıraları dene.";

	private static final ToolSpecification PROPOSE = ToolSpecification.builder().name("propose_goals")
			.description("Seçilen 3-5 hedefi bildirir")
			.parameters(JsonObjectSchema.builder()
					.addStringProperty("change_analysis", "Değişen satırlar önce ne yapıyordu, şimdi ne yapıyor, hangi kural "
							+ "bozulmuş olabilir? Değişiklik yoksa boş")
					.addProperty("goals", JsonArraySchema.builder()
							.items(JsonObjectSchema.builder()
									.addStringProperty("requirement", "Gereksinim numarası, ör. FR-TRD-01")
									.addStringProperty("setup", "Başlangıç: saat, piyasa açık mı kapalı mı, fiyat, lig")
									.addStringProperty("actions", "Sırayla 3-6 işlem")
									.addStringProperty("risk", "Bu sırada ne bozulabilir, nereden anlaşılır")
									.required("requirement", "setup", "actions", "risk").build())
							.build()).required("change_analysis", "goals").build())
			.build();

	private final Requirements requirements;
	private final TestCatalog tests;
	private final ChangedCode changes;

	public GoalPlanner(Requirements requirements, TestCatalog tests, ChangedCode changes) {
		this.requirements = requirements;
		this.tests = tests;
		this.changes = changes;
	}

	List<Goal> plan(LlmGateway llm) {
		List<ChatMessage> messages = List.of(SystemMessage.from(Prompts.PLANNER), UserMessage.from(question()));
		while (true) {
			try {
				return complete(read(llm.chat(messages, List.of(PROPOSE)).aiMessage().toolExecutionRequests()));
			} catch (ProviderSwitched e) {
				// Aynı soru yedek modele sorulur.
			}
		}
	}

	private String question() {
		StringBuilder titles = new StringBuilder();
		candidates().forEach(each -> titles.append(each).append('\n'));
		StringBuilder least = new StringBuilder();
		leastTested().stream().limit(LEAST_TESTED)
				.forEach(each -> least.append(each.no()).append(": ").append(tests.count(each.no())).append(" test\n"));
		StringBuilder tried = new StringBuilder();
		ScenarioRunner.ALL.forEach(each -> tried.append(each.name()).append(' ').append(each.rules()).append('\n'));
		return Prompts.plan(titles.toString(), least.toString(), tried.toString(),
				shorten(changes.diff(), DIFF_LIMIT));
	}

	private List<Requirement> leastTested() {
		return candidates().stream().sorted(Comparator.comparingInt(each -> tests.count(each.no()))).toList();
	}

	private List<Requirement> candidates() {
		return requirements.explorable().stream().filter(this::isCandidate).toList();
	}

	private boolean isCandidate(Requirement requirement) {
		return requirement.isExplorable() && (!requirement.isListing() || changes.areas().contains(requirement.area()));
	}

	private List<Goal> read(List<ToolExecutionRequest> calls) {
		List<Goal> goals = new ArrayList<>();
		for (ToolExecutionRequest call : calls) {
			for (JsonNode node : Json.parse(call.arguments()).path("goals")) {
				Requirement requirement = requirements.find(node.path("requirement").asText());
				String attempt = Stream.of("setup", "actions", "risk").map(field -> text(node.path(field)))
						.filter(text -> !text.isEmpty()).collect(Collectors.joining(" → "));
				if (requirement != null && isCandidate(requirement) && !contains(goals, requirement)) {
					goals.add(new Goal(requirement, attempt.isEmpty() ? DEFAULT_ATTEMPT : shorten(attempt, ATTEMPT_LIMIT), true));
				}
			}
		}
		return goals;
	}

	// Model işlemleri bazen metin yerine liste olarak yollar.
	private static String text(JsonNode node) {
		return node.isArray() ? node.valueStream().map(GoalPlanner::text).collect(Collectors.joining(", "))
				: node.asText("").strip();
	}

	// Süre ya da istek sınırı sonraki hedefleri kesebilir, bu yüzden değişen kodun hedefi en öne geçer.
	List<Goal> complete(List<Goal> proposed) {
		List<Goal> goals = new ArrayList<>(proposed);
		goals.stream().filter(this::isAboutChange).findFirst().or(this::goalForChange).ifPresent(first -> {
			goals.remove(first);
			goals.addFirst(first);
		});
		for (Requirement requirement : leastTested()) {
			if (goals.size() >= MIN_GOALS) {
				break;
			}
			if (!contains(goals, requirement)) {
				goals.add(new Goal(requirement, DEFAULT_ATTEMPT, false));
			}
		}
		return List.copyOf(goals.subList(0, Math.min(goals.size(), MAX_GOALS)));
	}

	// Hedef değişen kodun alanındaysa LLM'e verilecek kısa diff, değilse boş metin.
	String changeFor(Goal goal) {
		return isAboutChange(goal) ? shorten(changes.diff(), GOAL_DIFF_LIMIT) : "";
	}

	private static String shorten(String text, int limit) {
		return text.length() <= limit ? text : text.substring(0, limit) + "… (kısaltıldı)";
	}

	private boolean isAboutChange(Goal goal) {
		return changes.areas().contains(goal.requirement().area());
	}

	private Optional<Goal> goalForChange() {
		return leastTested().stream().filter(each -> changes.areas().contains(each.area())).findFirst()
				.map(each -> new Goal(each, DEFAULT_ATTEMPT, false));
	}

	private static boolean contains(List<Goal> goals, Requirement requirement) {
		return goals.stream().anyMatch(goal -> goal.requirement().equals(requirement));
	}
}
