// P-13.1 – Çıkış kodlarının ve parametrelerin testleri, P-13.2 – hatada 1 kodu
package com.muhammedsabri.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.llm.LlmProvider;
import com.muhammedsabri.agent.scenario.BuyAndSellScenario;

class AgentMainTest {

	private final ByteArrayOutputStream output = new ByteArrayOutputStream();

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"--max-seconds=60 | --target zorunlu",
			"--target=https://borsalig.onrender.com | sadece http://localhost",
			"--target=http://localhost:1 --max-second=5 | Bilinmeyen parametre: --max-second=5",
			"--target=http://localhost:1 --max-seconds=0 | --max-seconds pozitif bir sayı olmalı",
			"--target=http://localhost:1 --max-llm-calls=cok | --max-llm-calls pozitif bir sayı olmalı" })
	@DisplayName("NFR-CI-06 yanlış parametrede ajan 2 koduyla ve açık bir mesajla çıkar")
	void rejectsWrongOptions(String args, String message) {
		assertEquals(2, run(Map.of("TEST_USER_PASSWORD", "sifre"), args.split(" ")));
		assertTrue(printed().contains(message), printed());
	}

	@Test
	@DisplayName("NFR-CI-06 uygulama kapalıysa ajan 2 koduyla çıkar")
	void failsWhenApplicationIsDown() throws Exception {
		int freePort;
		try (ServerSocket socket = new ServerSocket(0)) {
			freePort = socket.getLocalPort();
		}
		assertEquals(2, run(Map.of("TEST_USER_PASSWORD", "sifre"), "--target=http://localhost:" + freePort));
		assertTrue(printed().contains("Uygulamadan cevap alınamadı"), printed());
	}

	@Test
	@DisplayName("NFR-CI-06 uygulama hazır değilse (health 503) ajan 2 koduyla çıkar")
	void failsWhenApplicationIsUnhealthy() throws Exception {
		try (FakeServer server = new FakeServer(call -> new FakeServer.Reply(503, "{\"status\":\"DOWN\"}"))) {
			assertEquals(2, run(Map.of("TEST_USER_PASSWORD", "sifre"), "--target=" + server.url()));
			assertTrue(printed().contains("503"), printed());
		}
	}

	@Test
	@DisplayName("NFR-SEC-02 test kullanıcısının şifresi ortam değişkeninden gelir, yoksa ajan 2 koduyla çıkar")
	void failsWithoutPassword() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.ok("null"))) {
			assertEquals(2, run(Map.of(), "--target=" + server.url()));
			assertTrue(printed().contains("TEST_USER_PASSWORD"), printed());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 / INV-01 hata yoksa 0, hakem kesin hata bulursa 1 koduyla çıkar")
	void returnsRefereeVerdict() throws Exception {
		FakeBorsalig borsalig = new FakeBorsalig();
		try (FakeServer server = new FakeServer(borsalig)) {
			assertEquals(0, run(Map.of("TEST_USER_PASSWORD", "sifre"), "--target=" + server.url()), this::printed);
			borsalig.cash = "-5.00";
			assertEquals(1, run(Map.of("TEST_USER_PASSWORD", "sifre"), "--target=" + server.url()), this::printed);
			assertTrue(printed().contains("[RED] INV-01"), printed());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 sabit senaryoda hata bulununca ajan 1 koduyla çıkar, senaryo ve bulgu yazılır")
	void returnsScenarioVerdict() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			int code = new AgentMain(Map.of("TEST_USER_PASSWORD", "sifre"), new PrintStream(output, true, StandardCharsets.UTF_8),
					List.of(new BuyAndSellScenario()), List::of).run(new String[] { "--target=" + server.url() });
			// Sahte uygulama emri kabul eder ama nakdi değiştirmez.
			assertEquals(1, code, printed());
			assertTrue(printed().contains("✗ Alım ve satım"), printed());
			assertTrue(printed().contains("  [RED] FR-TRD-02 – beklenen: 10 THYAO @100 alımdan sonra cashBalance = 98998.00, "
					+ "görülen: 100000.00"), printed());
		}
	}

	@Test
	@DisplayName("NFR-CI-07 geçersiz LLM anahtarında ajan senaryolara başlamadan 2 koduyla çıkar, anahtarı yazmaz")
	void failsWithInvalidLlmKey() throws Exception {
		Map<String, String> env = Map.of("TEST_USER_PASSWORD", "sifre", "GEMINI_API_KEY", "gemini-gizli", "GROQ_API_KEY",
				"groq-gizli");
		try (FakeServer server = new FakeServer(new FakeBorsalig());
				FakeServer llm = new FakeServer(call -> new FakeServer.Reply(400, "{\"reason\":\"API_KEY_INVALID\"}"))) {
			int code = new AgentMain(env, new PrintStream(output, true, StandardCharsets.UTF_8), List.of(new BuyAndSellScenario()),
					() -> LlmProvider.from(env, llm.url(), llm.url())).run(new String[] { "--target=" + server.url() });
			assertEquals(2, code, printed());
			assertTrue(printed().contains("GEMINI_API_KEY geçersiz"), printed());
			assertFalse(printed().contains("gizli") || printed().contains("Alım ve satım"), printed());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 ajanın kendi çökmesi de 2'dir, 1 (uygulamada hata) sanılmaz")
	void crashIsNotViolation() {
		assertEquals(2, new AgentMain(Map.of(), new PrintStream(output), List.of(), List::of).run(null));
		assertTrue(printed().contains("Ajan çöktü"), printed());
	}

	@Test
	@DisplayName("NFR-CI-06 verilmeyen parametreler varsayılanını alır")
	void readsDefaults() {
		assertEquals(new AgentOptions("http://localhost:8080", Path.of("docs/requirements.md"), Path.of("src/test/java"),
				null, Path.of("ai-report.json"), null, null, 120, 30),
				AgentOptions.parse(new String[] { "--target=http://localhost:8080" }));
	}

	private int run(Map<String, String> env, String... args) {
		return new AgentMain(env, new PrintStream(output, true, StandardCharsets.UTF_8), List.of(), List::of).run(args);
	}

	private String printed() {
		return output.toString(StandardCharsets.UTF_8);
	}
}
