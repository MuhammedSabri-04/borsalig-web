// P-13.5 – Cevapları testin yazdığı sahte LLM
package com.muhammedsabri.agent.llm;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.agent.api.Json;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

// Sıradaki cevabı verir, cevaplar bitince "bitti" der.
public class ScriptedLlm implements ChatModel {

	private final Deque<Object> answers = new ArrayDeque<>();
	private final List<List<ChatMessage>> questions = new ArrayList<>();

	public ScriptedLlm calls(ToolExecutionRequest... calls) {
		answers.add(AiMessage.from(Arrays.asList(calls)));
		return this;
	}

	public ScriptedLlm says(String text) {
		answers.add(AiMessage.from(text));
		return this;
	}

	// 404 tekrar denenmez, model hemen bırakılır.
	public ScriptedLlm goesDown() {
		answers.add(new LangChain4jException(new HttpException(404, "model yok")));
		return this;
	}

	// Groq'un, model bozuk JSON üretince verdiği cevap. Üç kez denenir.
	public ScriptedLlm breaksJson() {
		for (int i = 0; i < 3; i++) {
			answers.add(new LangChain4jException(new HttpException(400, "{\"error\":{\"code\":\"tool_use_failed\"}}")));
		}
		return this;
	}

	public static ToolExecutionRequest call(String tool, Map<String, ?> arguments) {
		return ToolExecutionRequest.builder().id("cagri").name(tool).arguments(Json.write(arguments)).build();
	}

	// Modele giden konuşmalar, soru sırasıyla.
	public List<List<ChatMessage>> questions() {
		return questions;
	}

	// Son sorudaki araç cevapları, sırayla.
	public List<String> toolAnswers() {
		return questions.getLast().stream().filter(ToolExecutionResultMessage.class::isInstance)
				.map(message -> ((ToolExecutionResultMessage) message).text()).toList();
	}

	@Override
	public ChatResponse doChat(ChatRequest request) {
		questions.add(List.copyOf(request.messages()));
		Object answer = answers.isEmpty() ? AiMessage.from("bitti") : answers.remove();
		if (answer instanceof RuntimeException failure) {
			throw failure;
		}
		return ChatResponse.builder().aiMessage((AiMessage) answer).build();
	}

	// keyCheckUrl: anahtar kontrolünün soracağı adres, kontrol yapılmayacaksa null.
	public static LlmProvider provider(String name, ChatModel model, String keyCheckUrl) {
		return new LlmProvider(name, name + "_KEY", "gizli-anahtar", "model", model,
				keyCheckUrl == null ? null : HttpRequest.newBuilder(URI.create(keyCheckUrl)).build(), 1_000, 1_000_000);
	}

	public static LlmGateway gateway(int maxCalls, ScriptedLlm... models) {
		List<LlmProvider> providers = new ArrayList<>();
		for (ScriptedLlm model : models) {
			providers.add(provider("Model" + (providers.size() + 1), model, null));
		}
		return new LlmGateway(providers, maxCalls, Duration.ofSeconds(60), new Time() {

			private long skipped;

			@Override
			public long millis() {
				return Time.SYSTEM.millis() + skipped;
			}

			// Denemeler arasındaki saniyeler testte beklenmez.
			@Override
			public void sleep(long millis) {
				skipped += millis;
			}
		});
	}
}
