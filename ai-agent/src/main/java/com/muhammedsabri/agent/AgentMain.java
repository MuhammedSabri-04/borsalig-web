// P-13.1 – Ajanın giriş noktası ve çıkış kodları, P-13.2 – başlangıç durumunun denetimi, P-13.3 – sabit senaryolar, P-13.4 – LLM anahtarları, P-13.5 – keşif, P-13.6 – eksik testler, olası neden ve rapor, P-13.9 – write-tests, P-13.11 – repair-tests
package com.muhammedsabri.agent;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

import com.muhammedsabri.agent.analysis.LogAnalyst;
import com.muhammedsabri.agent.analysis.LogAnalyst.Diagnosis;
import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.Mask;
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
import com.muhammedsabri.agent.report.Report;
import com.muhammedsabri.agent.report.ReportWriter;
import com.muhammedsabri.agent.scenario.FixedScenario;
import com.muhammedsabri.agent.scenario.ScenarioResult;
import com.muhammedsabri.agent.scenario.ScenarioRunner;
import com.muhammedsabri.agent.testwriter.Maven;

public class AgentMain {

	// Pipeline sonucu bu koddan okur: 0 dışındaki her kod aşamayı kırar ve deploy'u durdurur (NFR-CI-06).
	static final int CLEAN = 0;
	static final int VIOLATION = 1;
	static final int FAILED = 2;

	private static final String WRITE_TESTS = "write-tests";
	private static final String REPAIR_TESTS = "repair-tests";
	private static final int INVESTORS = 2;
	private static final Duration DIAGNOSIS_TIME = Duration.ofSeconds(15);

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
		Report report = new Report();
		AgentOptions options = null;
		int code;
		try {
			if (args.length > 0 && args[0].equals(WRITE_TESTS)) {
				return writeTests(Arrays.copyOfRange(args, 1, args.length));
			}
			if (args.length > 0 && args[0].equals(REPAIR_TESTS)) {
				return repairTests(Arrays.copyOfRange(args, 1, args.length));
			}
			options = AgentOptions.parse(args);
			code = test(options, report);
		} catch (AgentException e) {
			out.println("Ajan çalışamadı: " + e.getMessage());
			report.failed(e.getMessage());
			code = FAILED;
		} catch (Throwable e) {
			// Yakalanmasaydı JVM 1 koduyla çıkardı, yani ajanın kendi hatası "uygulamada hata bulundu" sanılırdı.
			out.println("Ajan çöktü:");
			e.printStackTrace(out);
			report.failed("Ajan çöktü: " + e);
			code = FAILED;
		}
		return options == null ? code : write(report, code, options);
	}

	// Test yazılamaması hata değildir, bu komut 1 dönmez. Ajan çalışamazsa run() 2 döner.
	private int writeTests(String[] args) {
		WriteTestsOptions options = WriteTestsOptions.parse(args);
		new WriteTests(options, verifiedProviders(), new Maven(options.project(), env), new Mask(env), out).run();
		return CLEAN;
	}

	// Pipeline zaten kırmızıdır, kırılan test bulunması çıkış kodunu değiştirmez.
	private int repairTests(String[] args) {
		RepairTestsOptions options = RepairTestsOptions.parse(args);
		new RepairTests(options, this::verifiedProviders, new Maven(options.project(), env), new Mask(env), out).run();
		return CLEAN;
	}

	// Yazılamayan rapor sessizce geçilmez: sonucu kimse göremezdi (NFR-CI-08).
	private int write(Report report, int code, AgentOptions options) {
		try {
			new ReportWriter(new Mask(env)).write(report, code, options.report(), options.summary());
			out.println("Rapor yazıldı: " + options.report());
			return code;
		} catch (IOException | RuntimeException e) {
			out.println("Rapor yazılamadı: " + e);
			return code == CLEAN ? FAILED : code;
		}
	}

	private int test(AgentOptions options, Report report) {
		long start = System.nanoTime();
		new BorsaligClient(options.target()).requireUp();
		String password = requiredEnv("TEST_USER_PASSWORD");
		// Yanlış dosya yolu senaryolardan sonra değil, baştan görülsün.
		Requirements requirements = Requirements.read(options.requirements());
		TestCatalog tests = TestCatalog.read(options.testsDir());
		ChangedCode changes = ChangedCode.since(Path.of("."), options.baseSha());
		List<LlmProvider> llmProviders = verifiedProviders();
		LlmGateway llm = new LlmGateway(llmProviders, options.maxLlmCalls(),
				Duration.ofSeconds(options.maxSeconds()).minusNanos(System.nanoTime() - start));
		report.started(changes, llm);
		// Sadece dosyalara bakar. Sabit senaryolar LLM kullanmaz, bu yüzden aynı anda sorulur ve keşfin süresinden yemez.
		CompletableFuture<MissingTests> missingTests = CompletableFuture
				.supplyAsync(() -> MissingTests.find(requirements, tests, changes, llm, 1));

		World world = World.start(options.target(), password, INVESTORS);
		out.println("Uygulama hazır: saat, fiyatlar ve " + world.investors().size() + " yeni yatırımcı ayarlandı.");
		List<Finding> atStart = new Referee(world).audit();
		atStart.forEach(out::println);
		report.addStart(atStart);
		new ScenarioRunner(options.target(), password).run(scenarios, result -> {
			print(result);
			report.add(result);
		});
		report.missingTests(resultOf(missingTests));
		print(report.missingTests());

		explore(options, password, new GoalPlanner(requirements, tests, changes), requirements, changes, llm, report);
		if (report.hasRed()) {
			LogAnalyst analyst = new LogAnalyst(options.log(), changes, new Mask(env));
			report.diagnosis(analyst.explain(report.redCases(), llm));
			print(report.diagnosis());
		}
		// Sadece kesin hata (RED) deploy'u durdurur, şüphe (YELLOW) rapora yazılır (K14).
		return report.hasRed() ? VIOLATION : CLEAN;
	}

	// İki anahtar da baştan denenir: yedeğin bozuk olduğu ona ihtiyaç duyulunca ortaya çıkmasın (K15).
	private List<LlmProvider> verifiedProviders() {
		List<LlmProvider> llmProviders = providers.get();
		for (LlmProvider provider : llmProviders) {
			out.println(provider + ": " + provider.keyName()
					+ (provider.verifyKey() ? " geçerli." : " kontrol edilemedi, sağlayıcı şu an cevap vermiyor."));
		}
		return llmProviders;
	}

	// Anahtar o arada geçersiz olduysa asıl hata görünsün.
	private static MissingTests resultOf(CompletableFuture<MissingTests> missingTests) {
		try {
			return missingTests.join();
		} catch (CompletionException e) {
			throw e.getCause() instanceof RuntimeException cause ? cause : e;
		}
	}

	// LLM'e ulaşılamaması çıkış kodunu değiştirmez: o gün kararı sabit senaryolar verir (K15).
	private void explore(AgentOptions options, String password, GoalPlanner planner, Requirements requirements,
			ChangedCode changes, LlmGateway llm, Report report) {
		out.println("Keşif başlıyor, değişen kod: "
				+ (changes.note() != null ? changes.note() : changes.diff().isEmpty() ? "yok" : changes.areas()));
		// Keşif her şeyi harcasaydı bulduğu hatanın nedeni sorulamazdı.
		llm.reserve(1, DIAGNOSIS_TIME);
		Exploration exploration = new AgentLoop(options.target(), password, requirements, llm).run(planner, result -> {
			print(result);
			report.add(result);
		});
		llm.reserve(0, Duration.ZERO);
		report.exploration(exploration);
		if (exploration.stopped() != null) {
			out.println("Keşif durdu: " + exploration.stopped());
		}
		if (exploration.unavailable() != null) {
			// GitHub bu biçimdeki satırı çalışmanın sayfasında uyarı olarak gösterir (NFR-CI-07).
			out.println("::warning title=AI test ajanı::AI keşfi yapılamadı: "
					+ exploration.unavailable().replace("%", "%25").replaceAll("\\s+", " "));
		}
		exploration.untried().forEach(goal -> out.println("- Denenmedi " + goal.requirement() + ": " + goal.attempt()));
		llm.events().forEach(event -> out.println("Bırakılan model: " + event));
		llm.usage().stream().filter(usage -> usage.calls() > 0).forEach(out::println);
	}

	private void print(MissingTests missing) {
		out.println("Eksik testler: " + missing.untested().size() + " gereksinimin testi yok, " + missing.unnumbered().size()
				+ " testin numarası yok, "
				+ (missing.note() == null ? missing.gaps().size() + " öneri" : "öneri sorulamadı: " + missing.note()));
		missing.gaps().forEach(gap -> out.println("  " + gap.requirement() + ": " + (gap.missing().isEmpty() ? gap.quote() : gap.missing())));
	}

	private void print(Diagnosis diagnosis) {
		out.println("Olası neden (LLM'in yorumu): "
				+ (diagnosis.note() == null ? diagnosis.cause() : "sorulamadı, " + diagnosis.note()));
		diagnosis.log().forEach(line -> out.println("  log: " + line));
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
