// P-13.5 – Ajan döngüsü: LLM'e sor → aracı çalıştır → hakem denetlesin → sonucu LLM'e ver
package com.muhammedsabri.agent.explore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.Replay;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.explore.GoalResult.End;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.ProviderSwitched;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.referee.Referee;
import com.muhammedsabri.agent.scenario.EndpointTable;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;

// LLM nereyi deneyeceğini seçer, hata olup olmadığına Referee karar verir (K14). LLM'in "hata yok" demesi kırmızı
// bulguyu silmez, "hata var" demesi kırmızı bulgu üretmez.
public class AgentLoop {

	static final int MAX_TURNS = 8;
	static final int MAX_CALLS_PER_TURN = 5;

	// Bundan önce "bitti" diyen model bir kez geri çevrilir.
	private static final int EARLY_TURNS = 5;

	private static final int INVESTORS = 2;

	private final String target;
	private final String readyUserPassword;
	private final Requirements requirements;
	private final LlmGateway llm;

	public AgentLoop(String target, String readyUserPassword, Requirements requirements, LlmGateway llm) {
		this.target = target;
		this.readyUserPassword = readyUserPassword;
		this.requirements = requirements;
		this.llm = llm;
	}

	// listener: biten her hedef hemen bildirilir.
	public Exploration run(GoalPlanner planner, Consumer<GoalResult> listener) {
		List<GoalResult> results = new ArrayList<>();
		List<Goal> goals = List.of();
		try {
			goals = planner.plan(llm);
			for (Goal goal : goals) {
				GoalResult result = pursue(goal, planner.changeFor(goal));
				results.add(result);
				listener.accept(result);
			}
			return new Exploration(results, List.of(), null, null);
		} catch (LlmLimitReached e) {
			return new Exploration(results, rest(goals, results), null, e.getMessage());
		} catch (LlmUnavailable e) {
			return new Exploration(results, rest(goals, results), e.getMessage(), null);
		}
	}

	private static List<Goal> rest(List<Goal> goals, List<GoalResult> results) {
		return goals.subList(results.size(), goals.size());
	}

	private GoalResult pursue(Goal goal, String change) {
		long start = System.nanoTime();
		// Model değişse de bildirilmiş şüphe kaybolmaz.
		List<Finding> suspicions = new ArrayList<>();
		while (true) {
			try {
				return attempt(goal, change, suspicions, start);
			} catch (ProviderSwitched e) {
				// Yarım konuşma başka modele devredilmez, hedef temiz bir dünyada baştan başlar (K15).
			}
		}
	}

	private GoalResult attempt(Goal goal, String change, List<Finding> suspicions, long start) {
		World world = World.start(target, readyUserPassword, INVESTORS);
		Tools tools = new Tools(world, requirements, suspicions);
		Referee referee = new Referee(world);
		List<ChatMessage> messages = new ArrayList<>();
		messages.add(SystemMessage.from(Prompts.explorer(MAX_TURNS, MAX_CALLS_PER_TURN)));
		messages.add(UserMessage.from(Prompts.goal(goal.requirement() + "\nKabul kriteri: " + goal.requirement().criterion(),
				goal.attempt(), tools.describeWorld(), EndpointTable.forInvestor(addressesOf(goal.requirement().area())),
				change)));

		List<ToolCall> calls = new ArrayList<>();
		End end = End.TURN_LIMIT;
		String conclusion = "";
		int turns = 0;
		boolean pushedBack = false;
		// İlk denetim başlangıç durumunu kaydeder: sıralama ve işlem kuralları öncekiyle karşılaştırır.
		List<Finding> red = referee.audit();
		while (red.isEmpty() && turns < MAX_TURNS) {
			AiMessage answer;
			try {
				answer = llm.chat(messages, tools.specifications()).aiMessage();
			} catch (RequestFailed e) {
				end = End.REQUEST_FAILED;
				break;
			} catch (LlmLimitReached | LlmUnavailable e) {
				if (turns == 0) {
					throw e;
				}
				// Bu hedefin adımları ve şüpheleri kaybolmasın. Aynı hata sonraki hedefin ilk sorusunda keşfi bitirir.
				end = e instanceof LlmLimitReached ? End.LLM_LIMIT : End.LLM_UNAVAILABLE;
				break;
			}
			turns++;
			messages.add(answer);
			if (!answer.hasToolExecutionRequests()) {
				if (!pushedBack && turns < EARLY_TURNS) {
					pushedBack = true;
					messages.add(UserMessage.from(Prompts.KEEP_GOING));
					continue;
				}
				conclusion = answer.text() == null ? "" : answer.text().strip();
				end = End.DONE;
				break;
			}
			red = runTools(answer.toolExecutionRequests(), tools, referee, messages, calls, MAX_TURNS - turns);
		}

		List<Finding> findings = new ArrayList<>(suspicions);
		if (!red.isEmpty()) {
			end = End.RED;
			findings.addAll(0, repeat(world, red));
		}
		return new GoalResult(goal, end, conclusion, findings, calls, world.steps(), turns,
				(System.nanoTime() - start) / 1_000_000);
	}

	// Her araçtan sonra hakem denetler. İlk kırmızıda durulur: sonraki adımlar bozuk duruma dayanırdı.
	private static List<Finding> runTools(List<ToolExecutionRequest> requests, Tools tools, Referee referee,
			List<ChatMessage> messages, List<ToolCall> calls, int turnsLeft) {
		for (int i = 0; i < requests.size(); i++) {
			String answer = i < MAX_CALLS_PER_TURN ? tools.run(requests.get(i))
					: "HATA: çalıştırılmadı, bir adımda en fazla " + MAX_CALLS_PER_TURN + " araç çağrılabilir";
			calls.add(new ToolCall(requests.get(i).name(), requests.get(i).arguments(), answer));
			List<Finding> red = referee.audit();
			if (!red.isEmpty()) {
				return red;
			}
			if (i == requests.size() - 1) {
				answer += turnsLeft == 1 ? "\n(Son adımın: şüphen varsa bildir, yoksa sonucu yaz)"
						: "\n(Kalan adım: " + turnsLeft + ")";
			}
			// Her çağrının cevabı olmak zorundadır, yoksa model sonraki isteği reddeder.
			messages.add(ToolExecutionResultMessage.from(requests.get(i), answer));
		}
		return List.of();
	}

	// Aynı adımlar temiz bir dünyada LLM olmadan bir kez daha atılır. Tekrarlanmasa da bulgu kırmızı kalır (K14).
	private List<Finding> repeat(World recorded, List<Finding> red) {
		Set<String> again = new HashSet<>();
		try {
			World fresh = World.start(target, readyUserPassword, INVESTORS);
			Referee referee = new Referee(fresh);
			Runnable audit = () -> referee.audit().forEach(finding -> again.add(finding.rule()));
			audit.run();
			Replay.run(recorded, fresh, audit);
		} catch (AgentException e) {
			// Tekrar yarıda kalsa da bulunan hata kaybolmasın.
			return red.stream().map(finding -> finding.withRepeat("tekrar denenemedi: " + e.getMessage())).toList();
		}
		return red.stream()
				.map(finding -> finding.withRepeat(again.contains(finding.rule()) ? "tekrarlandı" : "tekrarlanamadı"))
				.toList();
	}

	// Bütün adresler her soruda gönderilseydi Groq'un dakikalık token sınırı iki soruda dolardı.
	private static List<String> addressesOf(String area) {
		return switch (area) {
			case "AUTH" -> List.of("/api/v1/auth", "/api/v1/users/me");
			case "MKT", "SIM" -> List.of("/api/v1/markets", "/api/v1/sectors", "/api/v1/instruments", "/api/v1/orders");
			case "WCH" -> List.of("/api/v1/watchlists", "/api/v1/instruments");
			case "ALR", "NTF" -> List.of("/api/v1/alerts", "/api/v1/notifications", "/api/v1/leagues");
			case "ANN" -> List.of("/api/v1/announcements", "/api/v1/notifications");
			default -> List.of("/api/v1/orders", "/api/v1/portfolios", "/api/v1/leagues");
		};
	}
}
