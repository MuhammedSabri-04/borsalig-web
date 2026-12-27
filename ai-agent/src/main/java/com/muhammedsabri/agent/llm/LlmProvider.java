// P-13.4 – Bir LLM sağlayıcısı: anahtarı, modeli ve sınırları
package com.muhammedsabri.agent.llm;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.agent.AgentException;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.googleai.GeminiThinkingConfig;
import dev.langchain4j.model.googleai.GeminiThinkingConfig.GeminiThinkingLevel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

public final class LlmProvider {

	private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta";
	private static final String GROQ_URL = "https://api.groq.com/openai/v1";
	// Hesabın sınırı (AI Studio sayfasından).
	private static final int GEMINI_RPM = 15;
	private static final int GEMINI_TPM = 250_000;
	private static final Duration CHAT_TIMEOUT = Duration.ofSeconds(20);
	private static final Duration CAREFUL_TIMEOUT = Duration.ofSeconds(40);

	private final String name;
	private final String keyName;
	private final String key;
	private final String model;
	private final ChatModel chat;
	private final ChatModel careful;
	private final HttpRequest modelList;
	private final int requestsPerMinute;
	private final int tokensPerMinute;

	LlmProvider(String name, String keyName, String key, String model, ChatModel chat, HttpRequest modelList,
			int requestsPerMinute, int tokensPerMinute) {
		this(name, keyName, key, model, chat, chat, modelList, requestsPerMinute, tokensPerMinute);
	}

	private LlmProvider(String name, String keyName, String key, String model, ChatModel chat, ChatModel careful,
			HttpRequest modelList, int requestsPerMinute, int tokensPerMinute) {
		this.name = name;
		this.keyName = keyName;
		this.key = key;
		this.model = model;
		this.chat = chat;
		this.careful = careful;
		this.modelList = modelList;
		this.requestsPerMinute = requestsPerMinute;
		this.tokensPerMinute = tokensPerMinute;
	}

	// Kullanım sırasıyla: önce ana model, sonra yedek (K12).
	public static List<LlmProvider> from(Map<String, String> env) {
		return from(env, GEMINI_URL, GROQ_URL);
	}

	// Adresler ortam değişkeninden okunmaz: yanlış ya da kötü niyetli bir adres anahtarı alırdı. Testler sahte sunucuyu
	// buradan verir.
	public static List<LlmProvider> from(Map<String, String> env, String geminiUrl, String groqUrl) {
		return List.of(gemini(env, geminiUrl), groq(env, groqUrl));
	}

	private static LlmProvider gemini(Map<String, String> env, String url) {
		String key = key(env, "GEMINI_API_KEY");
		String model = env.getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite");
		int requests = geminiShare(env.get("GEMINI_RPM"));
		return new LlmProvider("Gemini", "GEMINI_API_KEY", key, model,
				gemini(url, key, model, GeminiThinkingLevel.MEDIUM, CHAT_TIMEOUT),
				gemini(url, key, model, GeminiThinkingLevel.HIGH, CAREFUL_TIMEOUT), modelList(url, "x-goog-api-key", key),
				requests, GEMINI_TPM / GEMINI_RPM * requests);
	}

	// Pipeline'da test ajanı ve test yazarı aynı anahtarı aynı anda kullanır, dakikadaki sınırı bölüşürler (K23).
	private static int geminiShare(String value) {
		if (value == null || value.isBlank()) {
			return GEMINI_RPM;
		}
		if (!value.matches("[1-9]|1[0-5]")) {
			throw new AgentException("GEMINI_RPM 1 ile " + GEMINI_RPM + " arasında olmalı: " + value);
		}
		return Integer.parseInt(value);
	}

	// Kütüphane düşünme düzeyini istek bazında değiştirmiyor, bu yüzden her düzey ayrı nesnedir.
	private static ChatModel gemini(String url, String key, String model, GeminiThinkingLevel level, Duration timeout) {
		// maxRetries(0): denemeleri LlmGateway sayar. Kütüphane de deneseydi istek sınırı habersiz aşılırdı.
		// Düşünce imzası açık: Gemini 3 araç çağrısıyla gelen imzayı sonraki istekte geri ister.
		// Düşünme düzeyi: varsayılanında model yüzeysel hedefler seçip ilk doğru cevapta duruyordu (P-13.5).
		return GoogleAiGeminiChatModel.builder().baseUrl(url).apiKey(key).modelName(model).timeout(timeout)
				.maxRetries(0).returnThinking(true).sendThinking(true)
				.thinkingConfig(GeminiThinkingConfig.builder().thinkingLevel(level).build()).build();
	}

	private static LlmProvider groq(Map<String, String> env, String url) {
		String key = key(env, "GROQ_API_KEY");
		String model = env.getOrDefault("GROQ_MODEL", "openai/gpt-oss-120b");
		ChatModel chat = OpenAiChatModel.builder().baseUrl(url).apiKey(key).modelName(model).timeout(CHAT_TIMEOUT)
				.maxRetries(0).build();
		return new LlmProvider("Groq", "GROQ_API_KEY", key, model, chat, modelList(url, "Authorization", "Bearer " + key), 10,
				8_000);
	}

	private static String key(Map<String, String> env, String name) {
		String value = env.getOrDefault(name, "").strip();
		if (value.isEmpty()) {
			throw new AgentException(name + " eksik. Yerelde .env, pipeline'da GitHub Secrets kontrol edilmeli");
		}
		// Böyle bir değer HTTP başlığına yazılamaz ve Java'nın hata mesajı anahtarı aynen gösterirdi (NFR-SEC-02).
		if (!value.matches("[!-~]+")) {
			throw new AgentException(name + " boşluk veya geçersiz karakter içeriyor");
		}
		return value;
	}

	private static HttpRequest modelList(String url, String header, String value) {
		return HttpRequest.newBuilder(URI.create(url + "/models")).header(header, value).timeout(Duration.ofSeconds(10))
				.build();
	}

	// Anahtarı model listesini isteyerek dener, kotadan yemez. Geçersizse ajan durur (NFR-CI-07). Cevap alınamazsa false:
	// ağ hatası, 429 ve 5xx anahtarın yanlış olduğunu göstermez.
	public boolean verifyKey() {
		HttpResponse<String> response;
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
			response = http.send(modelList, BodyHandlers.ofString());
		} catch (IOException e) {
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AgentException("Ajan durduruldu", e);
		}
		if (isKeyError(response.statusCode(), response.body())) {
			throw invalidKey();
		}
		return response.statusCode() == 200;
	}

	// Gemini geçersiz anahtara 401 değil 400 döner, nedeni gövdede yazar.
	static boolean isKeyError(int status, String body) {
		return status == 401 || status == 403 || status == 400 && body != null && body.contains("API_KEY_INVALID");
	}

	AgentException invalidKey() {
		return new AgentException(keyName + " geçersiz. Yerelde .env, pipeline'da GitHub Secrets kontrol edilmeli");
	}

	String mask(String text) {
		return text == null ? "" : text.replace(key, "***");
	}

	public String keyName() {
		return keyName;
	}

	String name() {
		return name;
	}

	String model() {
		return model;
	}

	ChatModel chat() {
		return chat;
	}

	// Aynı modelin daha uzun düşünen ayarı. Yedekte böyle bir ayar yok, chat() ile aynıdır.
	ChatModel careful() {
		return careful;
	}

	int requestsPerMinute() {
		return requestsPerMinute;
	}

	int tokensPerMinute() {
		return tokensPerMinute;
	}

	@Override
	public String toString() {
		return name + " (" + model + ")";
	}
}
