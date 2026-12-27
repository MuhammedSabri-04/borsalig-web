// P-13.4 – LLM ile konuşan tek yer: Gemini → Groq → LLM'siz (NFR-CI-07), P-13.6 – tek soru ve ayrılan pay
package com.muhammedsabri.agent.llm;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;

public class LlmGateway {

	// İlk denemeden sonraki beklemeler: toplam 3 deneme.
	private static final long[] PAUSES = { 2_000, 6_000 };

	private final List<Line> lines;
	private final int maxCalls;
	private final long deadline;
	private final Time time;
	private final List<String> events = new ArrayList<>();
	private int current;
	private int calls;
	private int reservedCalls;
	private long reservedMillis;

	public LlmGateway(List<LlmProvider> providers, int maxCalls, Duration maxTime) {
		this(providers, maxCalls, maxTime, Time.SYSTEM);
	}

	LlmGateway(List<LlmProvider> providers, int maxCalls, Duration maxTime, Time time) {
		this.lines = providers.stream().map(Line::new).toList();
		this.maxCalls = maxCalls;
		this.time = time;
		this.deadline = time.millis() + maxTime.toMillis();
	}

	// Bu kadarına dokunulmaz, sonraki işe kalır. Sıfır verilince pay serbest kalır.
	public void reserve(int calls, Duration time) {
		reservedCalls = calls;
		reservedMillis = time.toMillis();
	}

	// Tek soruluk işler için: model değişirse aynı soru yedeğe sorulur.
	public AiMessage ask(String system, String question, ToolSpecification... tools) {
		List<ChatMessage> messages = List.of(SystemMessage.from(system), UserMessage.from(question));
		while (true) {
			try {
				return chat(messages, List.of(tools)).aiMessage();
			} catch (ProviderSwitched e) {
				// Yedek modele geçildi.
			}
		}
	}

	// Yan işler için: daha uzun düşünen ayara en fazla "attempts" kez (1-3) sorulur. Olmazsa model bırakılmaz, yedeğe geçilmez.
	public AiMessage askCarefully(int attempts, String system, String question, ToolSpecification... tools) {
		Line line = currentLine();
		ChatRequest request = request(List.of(SystemMessage.from(system), UserMessage.from(question)), List.of(tools));
		for (int attempt = 1;; attempt++) {
			waitForTurn(line);
			LlmFailure failure;
			try {
				return line.send(line.provider.careful(), request).aiMessage();
			} catch (RuntimeException e) {
				failure = LlmFailure.of(e);
			}
			if (failure.isKeyError()) {
				throw line.provider.invalidKey();
			}
			if (attempt == attempts || !failure.isWorthRetrying()) {
				throw new RequestFailed(line.reason(failure));
			}
			long pause = failure.waitMillis() >= 0 ? failure.waitMillis() : PAUSES[attempt - 1];
			if (!fits(pause)) {
				throw new RequestFailed(line.reason(failure));
			}
			time.sleep(pause);
		}
	}

	// messages: konuşmanın tamamı. Model konuşmayı hatırlamaz, her istekte baştan gönderilir.
	public ChatResponse chat(List<ChatMessage> messages, List<ToolSpecification> tools) {
		Line line = currentLine();
		ChatRequest request = request(messages, tools);
		for (int attempt = 0;; attempt++) {
			waitForTurn(line);
			LlmFailure failure;
			try {
				return line.send(line.provider.chat(), request);
			} catch (RuntimeException e) {
				failure = LlmFailure.of(e);
			}
			if (failure.isKeyError()) {
				throw line.provider.invalidKey();
			}
			String reason = line.reason(failure);
			if (!failure.isWorthRetrying() || attempt == PAUSES.length) {
				throw failure.isOnlyThisRequest() ? new RequestFailed(reason) : giveUp(reason);
			}
			long pause = failure.waitMillis() >= 0 ? failure.waitMillis() : PAUSES[attempt];
			// Günlük kota dolduysa sunucu saatler söyler. Beklemek yerine yedeğe geçilir.
			if (!fits(pause)) {
				throw failure.isOnlyThisRequest() ? new RequestFailed(reason) : giveUp(reason);
			}
			time.sleep(pause);
		}
	}

	private Line currentLine() {
		if (current == lines.size()) {
			throw new LlmUnavailable(String.join("; ", events));
		}
		return lines.get(current);
	}

	private static ChatRequest request(List<ChatMessage> messages, List<ToolSpecification> tools) {
		return ChatRequest.builder().messages(messages).toolSpecifications(tools).build();
	}

	// Hız sınırı dolacaksa bekler. Beklemeye süre yetmiyorsa model sağlamdır, çalışma biter.
	private void waitForTurn(Line line) {
		if (calls >= maxCalls - reservedCalls) {
			throw new LlmLimitReached("LLM istek sınırı doldu: " + maxCalls);
		}
		long delay = line.pacer.delay(time.millis());
		if (!fits(delay)) {
			throw new LlmLimitReached("Süre doldu");
		}
		if (delay > 0) {
			time.sleep(delay);
		}
		calls++;
	}

	private boolean fits(long pause) {
		return time.millis() + pause < deadline - reservedMillis;
	}

	private RuntimeException giveUp(String reason) {
		events.add(reason);
		current++;
		return current < lines.size() ? new ProviderSwitched(reason) : new LlmUnavailable(String.join("; ", events));
	}

	// Hangi model neden bırakıldı.
	public List<String> events() {
		return List.copyOf(events);
	}

	public List<LlmUsage> usage() {
		return lines.stream().map(line -> new LlmUsage(line.provider.name(), line.provider.model(), line.calls,
				line.inputTokens, line.outputTokens)).toList();
	}

	private class Line {

		private final LlmProvider provider;
		private final Pacer pacer;
		private int calls;
		private long inputTokens;
		private long outputTokens;

		Line(LlmProvider provider) {
			this.provider = provider;
			this.pacer = new Pacer(provider.requestsPerMinute(), provider.tokensPerMinute());
		}

		String reason(LlmFailure failure) {
			return provider + ": " + provider.mask(failure.toString());
		}

		ChatResponse send(ChatModel model, ChatRequest request) {
			calls++;
			int total = 0;
			try {
				ChatResponse response = model.chat(request);
				TokenUsage tokens = response.tokenUsage();
				if (tokens != null) {
					total = orZero(tokens.totalTokenCount());
					inputTokens += orZero(tokens.inputTokenCount());
					// Gemini düşünme token'larını sadece toplama yazar.
					outputTokens += total - orZero(tokens.inputTokenCount());
				}
				return response;
			} finally {
				pacer.record(time.millis(), total);
			}
		}

		private static int orZero(Integer count) {
			return count == null ? 0 : count;
		}
	}
}
