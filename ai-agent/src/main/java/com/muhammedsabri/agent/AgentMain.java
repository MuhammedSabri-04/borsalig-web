// P-13.1 – Ajanın giriş noktası ve çıkış kodları, P-13.2 – başlangıç durumunun denetimi, P-13.3 – sabit senaryolar, P-13.4 – LLM anahtarları, P-13.5 – keşif
package com.muhammedsabri.agent;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.explore.AgentLoop;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Exploration;
import com.muhammedsabri.agent.explore.GoalPlanner;
import com.muhammedsabri.agent.explore.GoalResult;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmProvider;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.referee.Referee;
import com.muhammedsabri.agent.scenario.FixedScenario;
import com.muhammedsabri.agent.scenario.ScenarioResult;
import com.muhammedsabri.agent.scenario.ScenarioRunner;

public class AgentMain {

	// Pipeline sonucu bu koddan okur: 0 dışındaki her kod aşamayı kırar ve deploy'u durdurur (NFR-CI-06).
	static final int CLEAN = 0;
	static final int VIOLATION = 1;
	static final int FAILED = 2;

	private static final int INVESTORS = 2;

	private final Map<String, String> env;
	private final PrintStream out;
	private final List<FixedScenario> scenarios;
	// Anahtar eksikse get() hata verir, bu yüzden liste değil Supplier: hata run() içinde yakalanır.
	private final Supplier<List<LlmProvider>> providers;

	AgentMain(Map<String, String> env, PrintStream out, List<FixedScenario> scenarios,
			Supplier<List<LlmProvider>> providers) {
		this.env = env;
		this.out = out;
		this.scenarios = scenarios;
		this.providers = providers;
	}

	public static void main(String[] args) {
		// LangChain4j'nin kullandığı SLF4J "log ayarı yok" diye uyarır. Ajan kendi çıktısını yazar, uyarı logu kirletir.
		System.setProperty("slf4j.internal.verbosity", "ERROR");
		System.exit(new AgentMain(System.getenv(), System.out, ScenarioRunner.ALL,
				() -> LlmProvider.from(System.getenv())).run(args));
	}

	int run(String[] args) {
		try {
			return test(AgentOptions.parse(args));
		} catch (AgentException e) {
			out.println("Ajan çalışamadı: " + e.getMessage());
			return FAILED;
		} catch (Throwable e) {
			// Yakalanmasaydı JVM 1 koduyla çıkardı, yani ajanın kendi hatası "uygulamada hata bulundu" sanılırdı.
			out.println("Ajan çöktü:");
			e.printStackTrace(out);
			return FAILED;
		}
	}

	private int test(AgentOptions options) {
		long start = System.nanoTime();
		new BorsaligClient(options.target()).requireUp();
		String password = requiredEnv("TEST_USER_PASSWORD");
		// Yanlış dosya yolu senaryolardan sonra değil, baştan görülsün.
		Requirements requirements = Requirements.read(options.requirements());
		TestCatalog tests = TestCatalog.read(options.testsDir());
		// İki anahtar da baştan denenir: yedeğin bozuk olduğu ona ihtiyaç duyulunca ortaya çıkmasın (K15).
		List<LlmProvider> llmProviders = providers.get();
		for (LlmProvider provider : llmProviders) {
			out.println(provider + ": " + provider.keyName()
					+ (provider.verifyKey() ? " geçerli." : " kontrol edilemedi, sağlayıcı şu an cevap vermiyor."));
		}
		World world = World.start(options.target(), password, INVESTORS);
		out.println("Uygulama hazır: saat, fiyatlar ve " + world.investors().size() + " yeni yatırımcı ayarlandı.");
		List<Finding> findings = new ArrayList<>(new Referee(world).audit());
		findings.forEach(out::println);
		for (ScenarioResult result : new ScenarioRunner(options.target(), password).run(scenarios, this::print)) {
			findings.addAll(result.findings());
		}
		Duration left = Duration.ofSeconds(options.maxSeconds()).minusNanos(System.nanoTime() - start);
		LlmGateway llm = new LlmGateway(llmProviders, options.maxLlmCalls(), left);
		findings.addAll(explore(options, password, requirements, tests, llm).findings());
		// Sadece kesin hata (RED) deploy'u durdurur, şüphe (YELLOW) rapora yazılır (K14).
		return findings.stream().anyMatch(Finding::isRed) ? VIOLATION : CLEAN;
	}

	// LLM'e ulaşılamaması çıkış kodunu değiştirmez: o gün kararı sabit senaryolar verir (K15).
	private Exploration explore(AgentOptions options, String password, Requirements requirements, TestCatalog tests,
			LlmGateway llm) {
		ChangedCode changes = ChangedCode.since(Path.of("."), options.baseSha());
		out.println("Keşif başlıyor, değişen kod: "
				+ (changes.note() != null ? changes.note() : changes.diff().isEmpty() ? "yok" : changes.areas()));
		Exploration exploration = new AgentLoop(options.target(), password, requirements, llm)
				.run(new GoalPlanner(requirements, tests, changes), this::print);
		if (exploration.stopped() != null) {
			out.println("Keşif durdu: " + exploration.stopped());
		}
		if (exploration.unavailable() != null) {
			out.println("AI keşfi yapılamadı: " + exploration.unavailable());
		}
		exploration.untried().forEach(goal -> out.println("- Denenmedi " + goal.requirement() + ": " + goal.attempt()));
		llm.events().forEach(event -> out.println("Bırakılan model: " + event));
		llm.usage().stream().filter(usage -> usage.calls() > 0).forEach(out::println);
		return exploration;
	}

	private void print(GoalResult result) {
		out.println(result);
		result.calls().forEach(call -> out.println("    " + call));
		result.findings().forEach(finding -> out.println("  " + finding));
	}

	private void print(ScenarioResult result) {
		out.println(result);
		result.findings().forEach(finding -> out.println("  " + finding));
	}

	private String requiredEnv(String name) {
		String value = env.get(name);
		if (value == null || value.isBlank()) {
			throw new AgentException(name + " ortam değişkeni eksik");
		}
		return value;
	}
}
