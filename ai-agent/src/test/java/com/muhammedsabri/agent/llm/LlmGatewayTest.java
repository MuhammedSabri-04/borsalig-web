// P-13.4 – Kademeli geçiş, bekleme ve sınır testleri
package com.muhammedsabri.agent.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.muhammedsabri.agent.AgentException;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;

class LlmGatewayTest {

	private static final List<ChatMessage> ASK = List.of(UserMessage.from("FR-TRD-08'i dene"));
	private static final String DAILY_QUOTA = "Rate limit reached on requests per day (RPD). Please try again in 14m24s.";

	private final FakeTime time = new FakeTime();
	private final FakeModel gemini = new FakeModel();
	private final FakeModel groq = new FakeModel();

	@Test
	@DisplayName("NFR-CI-07 ana model çalışırken sadece o kullanılır")
	void usesMainModel() {
		LlmGateway gateway = gateway(30, 120);
		assertEquals("cevap", answer(gateway));
		assertEquals(1, gemini.calls);
		assertEquals(0, groq.calls);
		assertEquals(new LlmUsage("Gemini", "g-model", 1, 100, 50), gateway.usage().getFirst());
	}

	@Test
	@DisplayName("NFR-CI-07 geçici hata 2 ve 6 saniye arayla 3 kez denenir, düzelirse aynı modelle devam edilir")
	void retriesWithPauses() {
		gemini.fail(503, "UNAVAILABLE").fail(new LangChain4jException(new ConnectException("ag yok")));
		assertEquals("cevap", answer(gateway(30, 120)));
		assertEquals(3, gemini.calls);
		assertEquals(List.of(2_000L, 6_000L), time.sleeps);
		assertEquals(0, groq.calls);
	}

	@Test
	@DisplayName("NFR-CI-07 üç denemede de 429 alan ana model bırakılır, sonraki istek yedeğe gider")
	void switchesToBackup() {
		gemini.fail(429, "RESOURCE_EXHAUSTED").fail(429, "RESOURCE_EXHAUSTED").fail(429, "RESOURCE_EXHAUSTED");
		LlmGateway gateway = gateway(30, 120);

		ProviderSwitched e = assertThrows(ProviderSwitched.class, () -> answer(gateway));
		assertEquals("Gemini (g-model): 429 RESOURCE_EXHAUSTED", e.getMessage());
		assertEquals("cevap", answer(gateway));
		assertEquals("cevap", answer(gateway));
		assertEquals(3, gemini.calls, "Bırakılan modele geri dönülmez");
		assertEquals(2, groq.calls);
		assertEquals(List.of(e.getMessage()), gateway.events());
	}

	@Test
	@DisplayName("NFR-CI-07 yedek de düşerse LLM'siz moda geçilir, iki modelin nedeni de yazar")
	void reportsWhenBothAreDown() {
		gemini.fail(404, "model kapandı");
		groq.fail(429, DAILY_QUOTA);
		LlmGateway gateway = gateway(30, 120);

		assertThrows(ProviderSwitched.class, () -> answer(gateway));
		String reason = assertThrows(LlmUnavailable.class, () -> answer(gateway)).getMessage();
		assertTrue(reason.contains("Gemini (g-model): 404") && reason.contains("Groq (q-model): 429"), reason);
		// Sonraki istekler de hiçbir yere gitmeden aynı nedeni söyler.
		assertEquals(reason, assertThrows(LlmUnavailable.class, () -> answer(gateway)).getMessage());
		assertEquals(1, groq.calls);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"{\"retryDelay\": \"34s\"}                | 34000",
			"{\"retryDelay\":\"1.5s\"}                | 1500",
			"Please try again in 4.2s. Need more?     | 4200",
			"Please try again in 250ms.               | 250",
			"Please try again in 1m2.5s.              | 62500" })
	@DisplayName("NFR-CI-07 sunucu bekleme süresi söylüyorsa o kadar beklenir")
	void waitsAsLongAsServerSays(String body, long wait) {
		gemini.fail(429, body);
		answer(gateway(30, 120));
		assertEquals(List.of(wait), time.sleeps);
	}

	@Test
	@DisplayName("NFR-CI-07 günlük kota dolduysa saatlerce beklenmez, hemen yedeğe geçilir")
	void doesNotWaitForDailyQuota() {
		gemini.fail(429, DAILY_QUOTA);
		assertThrows(ProviderSwitched.class, () -> answer(gateway(30, 120)));
		assertEquals(1, gemini.calls);
		assertEquals(List.of(), time.sleeps);
	}

	@Test
	@DisplayName("NFR-CI-07 kapanmış model tekrar denenmez, hemen yedeğe geçilir")
	void doesNotRepeatHopelessRequest() {
		gemini.fail(404, "olmaz");
		assertThrows(ProviderSwitched.class, () -> answer(gateway(30, 120)));
		assertEquals(1, gemini.calls);
	}

	@Test
	@DisplayName("NFR-CI-07 çalışma sırasında iptal edilen anahtar kesinti sayılmaz, ajan durur")
	void revokedKeyStopsAgent() {
		gemini.fail(401, "revoked");
		AgentException e = assertThrows(AgentException.class, () -> answer(gateway(30, 120)));
		assertTrue(e.getMessage().startsWith("GEMINI_API_KEY geçersiz"), e.getMessage());
		assertEquals(0, groq.calls);
	}

	@Test
	@DisplayName("NFR-SEC-02 hata metninde geri gelen anahtar maskelenir")
	void masksKey() {
		gemini.fail(404, "no access with key gizli-anahtar");
		String reason = assertThrows(ProviderSwitched.class, () -> answer(gateway(30, 120))).getMessage();
		assertFalse(reason.contains("gizli-anahtar"), reason);
		assertTrue(reason.contains("***"), reason);
	}

	@Test
	@DisplayName("NFR-CI-07 / AC-13.8 istek sınırı başarısız denemelerle birlikte sayılır ve aşılmaz")
	void respectsCallLimit() {
		gemini.fail(503, "x");
		LlmGateway gateway = gateway(3, 120);
		answer(gateway);
		answer(gateway);
		assertThrows(LlmLimitReached.class, () -> answer(gateway));
		assertEquals(3, gemini.calls);
		assertEquals(List.of(), gateway.events(), "Sınırın dolması kesinti değildir");
	}

	@Test
	@DisplayName("NFR-CI-07 / AC-13.8 süre dolunca yeni istek atılmaz")
	void respectsTimeLimit() {
		LlmGateway gateway = gateway(30, 120);
		answer(gateway);
		time.now += 120_000;
		assertThrows(LlmLimitReached.class, () -> answer(gateway));
		assertEquals(1, gemini.calls);
	}

	@Test
	@DisplayName("NFR-CI-07 / AC-13.8 ayrılan istek ve süreye keşif dokunmaz, pay serbest kalınca kullanılır")
	void keepsReserve() {
		LlmGateway gateway = gateway(3, 100);
		gateway.reserve(1, Duration.ofSeconds(15));
		answer(gateway);
		answer(gateway);
		assertThrows(LlmLimitReached.class, () -> answer(gateway));
		gateway.reserve(0, Duration.ZERO);
		answer(gateway);
		assertEquals(3, gemini.calls);

		LlmGateway late = gateway(3, 100);
		late.reserve(0, Duration.ofSeconds(15));
		time.now += 86_000;
		assertThrows(LlmLimitReached.class, () -> answer(late));
		late.reserve(0, Duration.ZERO);
		answer(late);
	}

	@Test
	@DisplayName("NFR-CI-07 tek soruda model düşerse aynı soru yedeğe sorulur")
	void asksBackup() {
		ScriptedLlm first = new ScriptedLlm().goesDown();
		ScriptedLlm backup = new ScriptedLlm().says("cevap");
		assertEquals("cevap", ScriptedLlm.gateway(5, first, backup).ask("sistem", "soru").text());
		assertEquals(first.questions(), backup.questions());
		assertEquals(2, backup.questions().getFirst().size());
	}

	@Test
	@DisplayName("NFR-CI-07 bozuk JSON ve büyük istek modeli bıraktırmaz, sonraki soru aynı modele gider")
	void keepsModelAfterBadRequest() {
		ScriptedLlm groq = new ScriptedLlm().breaksJson().says("cevap");
		LlmGateway gateway = ScriptedLlm.gateway(5, groq);
		assertThrows(RequestFailed.class, () -> gateway.ask("sistem", "soru"));
		assertEquals("cevap", gateway.ask("sistem", "soru").text());
		assertEquals(List.of(), gateway.events());

		gemini.failures.add(new LangChain4jException(new HttpException(413, "Request too large")));
		LlmGateway large = gateway(30, 200);
		assertThrows(RequestFailed.class, () -> answer(large));
		answer(large);
		assertEquals(2, gemini.calls);
	}

	@Test
	@DisplayName("NFR-CI-07 yan iş tek kez denenir, hatası modeli bıraktırmaz; geçersiz anahtar yine ajanı durdurur")
	void sideJobKeepsModel() {
		gemini.fail(503, "yoğun");
		LlmGateway gateway = gateway(30, 120);
		assertTrue(assertThrows(RequestFailed.class, () -> gateway.askCarefully(1, "sistem", "soru")).getMessage().contains("503"));
		assertEquals(1, gemini.calls);
		answer(gateway);
		assertEquals(2, gemini.calls);
		assertEquals(0, groq.calls);
		assertEquals(2, gateway.usage().getFirst().calls());
		gemini.fail(400, "API_KEY_INVALID");
		assertThrows(AgentException.class, () -> gateway.askCarefully(1, "sistem", "soru"));

		LlmGateway limited = gateway(1, 120);
		limited.askCarefully(1, "sistem", "soru");
		assertThrows(LlmLimitReached.class, () -> limited.askCarefully(1, "sistem", "soru"));
	}

	// Gerçek hata: Gemini'nin anlık yoğunluğunda (503) test yazarı kural boşluklarını hiç göremeden devam etmişti.
	@Test
	@DisplayName("NFR-CI-07 / NFR-CI-09 üç deneme hakkı olan yan iş anlık yoğunluğu bekler, düzelmezse yine modeli bıraktırmaz")
	void sideJobRetries() {
		gemini.fail(503, "yoğun").fail(503, "yoğun");
		LlmGateway gateway = gateway(30, 120);
		assertEquals("cevap", gateway.askCarefully(3, "sistem", "soru").text());
		assertEquals(3, gemini.calls);
		assertEquals(List.of(2_000L, 6_000L), time.sleeps);

		gemini.fail(503, "yoğun").fail(503, "yoğun").fail(503, "yoğun");
		assertThrows(RequestFailed.class, () -> gateway.askCarefully(3, "sistem", "soru"));
		assertEquals(6, gemini.calls);
		gemini.fail(404, "model yok");
		assertThrows(RequestFailed.class, () -> gateway.askCarefully(3, "sistem", "soru"));
		assertEquals(7, gemini.calls);
		answer(gateway);
		assertEquals(0, groq.calls);
	}

	@Test
	@DisplayName("NFR-CI-07 dakikadaki istek sınırı dolunca 429 beklenmeden durulur")
	void pacesRequests() {
		LlmGateway gateway = new LlmGateway(List.of(provider("Gemini", gemini, 2, 250_000)), 30,
				Duration.ofSeconds(200), time);
		answer(gateway);
		time.now += 10_000;
		answer(gateway);
		assertEquals(List.of(), time.sleeps);
		answer(gateway);
		assertEquals(List.of(50_000L), time.sleeps, "İlk istek 60 saniyelik pencereden çıkana kadar");
	}

	@Test
	@DisplayName("NFR-CI-07 dakikadaki token sınırı dolacaksa istek bekletilir")
	void pacesTokens() {
		// Her istek 150 token. Üçüncüsü 450'ye çıkarırdı.
		LlmGateway gateway = new LlmGateway(List.of(provider("Groq", groq, 10, 400)), 30, Duration.ofSeconds(200), time);
		answer(gateway);
		time.now += 5_000;
		answer(gateway);
		assertEquals(List.of(), time.sleeps);
		answer(gateway);
		assertEquals(List.of(55_000L), time.sleeps);
	}

	@Test
	@DisplayName("NFR-CI-07 token sınırına tam ulaşan istek bekletilmez, başarısız istek sonraki tahmini sıfırlamaz")
	void tokenEstimate() {
		Pacer pacer = new Pacer(10, 300);
		pacer.record(0, 150);
		assertEquals(0, pacer.delay(1_000), "150 + 150 = 300, sınır aşılmıyor");
		// Hata alan istek 0 token yazar ama sıradaki istek yine 150 token harcayacak.
		pacer.record(2_000, 0);
		pacer.record(3_000, 150);
		pacer.record(4_000, 0);
		assertEquals(55_000, pacer.delay(5_000));
	}

	@Test
	@DisplayName("NFR-CI-07 / AC-13.8 süre sınırı gerçek saatle de çalışır")
	void realClockMovesForward() {
		long start = Time.SYSTEM.millis();
		Time.SYSTEM.sleep(30);
		assertTrue(Time.SYSTEM.millis() - start >= 25, "Windows'ta uyku birkaç ms erken bitebilir");

		LlmGateway gateway = new LlmGateway(List.of(provider("Gemini", gemini, 15, 250_000)), 30,
				Duration.ofMillis(20));
		Time.SYSTEM.sleep(40);
		assertThrows(LlmLimitReached.class, () -> answer(gateway));
	}

	@Test
	@DisplayName("NFR-CI-07 sınırdan büyük tek istek sonsuza kadar bekletilmez, sunucuya sorulur")
	void oversizedRequestIsStillSent() {
		LlmGateway gateway = new LlmGateway(List.of(provider("Groq", groq, 10, 100)), 30, Duration.ofSeconds(200), time);
		answer(gateway);
		answer(gateway);
		assertEquals(2, groq.calls);
		assertEquals(List.of(60_000L), time.sleeps);
	}

	private LlmGateway gateway(int maxCalls, int seconds) {
		return new LlmGateway(List.of(provider("Gemini", gemini, 15, 250_000), provider("Groq", groq, 10, 8_000)),
				maxCalls, Duration.ofSeconds(seconds), time);
	}

	private static LlmProvider provider(String name, ChatModel model, int requests, int tokens) {
		return new LlmProvider(name, name.toUpperCase(Locale.ROOT) + "_API_KEY", "gizli-anahtar",
				name.equals("Gemini") ? "g-model" : "q-model", model, null, requests, tokens);
	}

	private static String answer(LlmGateway gateway) {
		return gateway.chat(ASK, List.of()).aiMessage().text();
	}

	// Sıradaki hataları verir, bitince cevap döner.
	private static class FakeModel implements ChatModel {

		private final Deque<RuntimeException> failures = new ArrayDeque<>();
		private int calls;

		FakeModel fail(int status, String body) {
			return fail(new LangChain4jException(new HttpException(status, body)));
		}

		FakeModel fail(RuntimeException failure) {
			failures.add(failure);
			return this;
		}

		@Override
		public ChatResponse doChat(ChatRequest request) {
			calls++;
			if (!failures.isEmpty()) {
				throw failures.remove();
			}
			return ChatResponse.builder().aiMessage(AiMessage.from("cevap")).tokenUsage(new TokenUsage(100, 40, 150)).build();
		}
	}

	private static class FakeTime implements Time {

		private final List<Long> sleeps = new ArrayList<>();
		private long now = 1_000_000;

		@Override
		public long millis() {
			return now;
		}

		@Override
		public void sleep(long millis) {
			sleeps.add(millis);
			now += millis;
		}
	}
}
