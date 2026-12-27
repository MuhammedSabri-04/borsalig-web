// P-13.4 – Anahtar kontrolü ve gerçek istemcilerin sahte sunucuya karşı testleri
package com.muhammedsabri.agent.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Reply;

import dev.langchain4j.data.message.UserMessage;

class LlmProviderTest {

	private static final Map<String, String> KEYS = Map.of("GEMINI_API_KEY", "gemini-gizli", "GROQ_API_KEY", "groq-gizli");
	private static final String GEMINI_INVALID = "{\"error\":{\"code\":400,\"details\":[{\"reason\":\"API_KEY_INVALID\"}]}}";

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "0 | 400 | GEMINI_API_KEY", "0 | 403 | GEMINI_API_KEY", "1 | 401 | GROQ_API_KEY" })
	@DisplayName("NFR-CI-07 geçersiz anahtarda ajan durur, mesaj hangi anahtar olduğunu söyler")
	void rejectsInvalidKey(int index, int status, String keyName) throws Exception {
		try (FakeServer server = new FakeServer(call -> new Reply(status, GEMINI_INVALID))) {
			AgentException e = assertThrows(AgentException.class, () -> providers(server, KEYS).get(index).verifyKey());
			assertTrue(e.getMessage().startsWith(keyName + " geçersiz"), e.getMessage());
		}
	}

	@ParameterizedTest
	@ValueSource(ints = { 429, 500, 503, 400 })
	@DisplayName("NFR-CI-07 429, 5xx ve başka nedenli 400 anahtar hatası sayılmaz")
	void outageIsNotKeyError(int status) throws Exception {
		try (FakeServer server = new FakeServer(call -> new Reply(status, "{\"error\":{\"message\":\"baska\"}}"))) {
			for (LlmProvider provider : providers(server, KEYS)) {
				assertFalse(provider.verifyKey());
			}
		}
	}

	@Test
	@DisplayName("NFR-CI-07 sağlayıcıya hiç ulaşılamaması da anahtar hatası değildir")
	void networkErrorIsNotKeyError() throws Exception {
		List<LlmProvider> providers;
		try (FakeServer server = new FakeServer(call -> new Reply(200, "{}"))) {
			providers = providers(server, KEYS);
			assertTrue(providers.get(0).verifyKey() && providers.get(1).verifyKey());
			assertEquals(List.of("/models", "/models"), server.calls().stream().map(call -> call.path()).toList());
			assertEquals("groq-gizli", server.calls().get(1).token());
		}
		assertFalse(providers.get(0).verifyKey());
	}

	@ParameterizedTest
	@ValueSource(strings = { "GEMINI_API_KEY", "GROQ_API_KEY" })
	@DisplayName("NFR-CI-07 / NFR-SEC-02 eksik ve bozuk anahtar istek atılmadan reddedilir, değeri yazılmaz")
	void rejectsMissingOrBrokenKey(String name) {
		for (String value : new String[] { "", "  ", "iki parca", "satir\nsonu", "türkçe" }) {
			Map<String, String> env = new HashMap<>(KEYS);
			env.put(name, value);
			AgentException e = assertThrows(AgentException.class, () -> LlmProvider.from(env));
			assertTrue(e.getMessage().startsWith(name), e.getMessage());
			assertTrue(value.isBlank() || !e.getMessage().contains(value), e.getMessage());
		}
		Map<String, String> env = new HashMap<>(KEYS);
		env.remove(name);
		assertThrows(AgentException.class, () -> LlmProvider.from(env));
	}

	@Test
	@DisplayName("NFR-SEC-02 sağlayıcının yazısında anahtar yoktur, model adı ortam değişkeninden değişir")
	void hidesKeyAndReadsModel() {
		Map<String, String> env = new HashMap<>(KEYS);
		env.put("GROQ_MODEL", "baska-model");
		assertEquals("[Gemini (gemini-3.5-flash-lite), Groq (baska-model)]", LlmProvider.from(env).toString());
	}

	@Test
	@DisplayName("NFR-CI-07 GEMINI_RPM Gemini'nin istek ve token sınırını aynı oranda küçültür, Groq'unki değişmez")
	void sharesGeminiLimit() {
		Map<String, String> env = new HashMap<>(KEYS);
		assertEquals(15, LlmProvider.from(env).getFirst().requestsPerMinute());
		int requests = 0;
		int tokens = 0;
		for (String share : List.of("10", "5")) {
			env.put("GEMINI_RPM", share);
			LlmProvider gemini = LlmProvider.from(env).getFirst();
			assertEquals(Integer.parseInt(share), gemini.requestsPerMinute());
			requests += gemini.requestsPerMinute();
			tokens += gemini.tokensPerMinute();
			assertEquals(10, LlmProvider.from(env).getLast().requestsPerMinute());
			assertEquals(8_000, LlmProvider.from(env).getLast().tokensPerMinute());
		}
		assertEquals(15, requests);
		assertTrue(tokens > 249_000 && tokens <= 250_000, "İki pay birlikte sınırı aşmamalı: " + tokens);
		for (String wrong : List.of("0", "16", "-5", "on", "5.5")) {
			env.put("GEMINI_RPM", wrong);
			assertTrue(assertThrows(AgentException.class, () -> LlmProvider.from(env)).getMessage().startsWith("GEMINI_RPM"));
		}
	}

	@Test
	@DisplayName("NFR-CI-07 gerçek istemciler kendiliğinden tekrar denemez: her deneme bizim sınırımızdan sayılır")
	void libraryDoesNotRetry() throws Exception {
		try (FakeServer server = new FakeServer(call -> new Reply(503, "{\"error\":{\"message\":\"yogun\"}}"))) {
			for (LlmProvider provider : providers(server, KEYS)) {
				int before = server.calls().size();
				RuntimeException e = assertThrows(RuntimeException.class,
						() -> provider.chat().chat(UserMessage.from("merhaba")));
				assertEquals(1, server.calls().size() - before, provider.toString());
				assertEquals(503, LlmFailure.of(e).status());
			}
		}
	}

	@Test
	@DisplayName("NFR-CI-07 Gemini 429 dönünce ajan Groq'un cevabıyla devam eder")
	void fallsBackOverHttp() throws Exception {
		try (FakeServer server = new FakeServer(call -> call.path().contains("generateContent")
				? new Reply(429, "{\"error\":{\"details\":[{\"retryDelay\":\"40000s\"}]}}")
				: new Reply(200, """
						{"id":"1","model":"m","choices":[{"index":0,"finish_reason":"stop","message":{"role":"assistant","content":"tamam"}}],
						"usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}"""))) {
			LlmGateway gateway = new LlmGateway(providers(server, KEYS), 30, Duration.ofSeconds(30));
			assertThrows(ProviderSwitched.class, () -> gateway.chat(List.of(UserMessage.from("dene")), List.of()));
			assertEquals("tamam", gateway.chat(List.of(UserMessage.from("dene")), List.of()).aiMessage().text());
			assertEquals(List.of(new LlmUsage("Gemini", "gemini-3.5-flash-lite", 1, 0, 0),
					new LlmUsage("Groq", "openai/gpt-oss-120b", 1, 10, 5)), gateway.usage());
		}
	}

	private static List<LlmProvider> providers(FakeServer server, Map<String, String> env) {
		return LlmProvider.from(env, server.url(), server.url());
	}
}
