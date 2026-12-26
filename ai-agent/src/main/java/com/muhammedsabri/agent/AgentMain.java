// P-13.1 – Ajanın giriş noktası ve çıkış kodları, P-13.2 – başlangıç durumunun denetimi, P-13.3 – sabit senaryolar
package com.muhammedsabri.agent;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.World;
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

	AgentMain(Map<String, String> env, PrintStream out, List<FixedScenario> scenarios) {
		this.env = env;
		this.out = out;
		this.scenarios = scenarios;
	}

	public static void main(String[] args) {
		System.exit(new AgentMain(System.getenv(), System.out, ScenarioRunner.ALL).run(args));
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
		new BorsaligClient(options.target()).requireUp();
		String password = requiredEnv("TEST_USER_PASSWORD");
		World world = World.start(options.target(), password, INVESTORS);
		out.println("Uygulama hazır: saat, fiyatlar ve " + world.investors().size() + " yeni yatırımcı ayarlandı.");
		List<Finding> findings = new ArrayList<>(new Referee(world).audit());
		findings.forEach(out::println);
		for (ScenarioResult result : new ScenarioRunner(options.target(), password).run(scenarios, this::print)) {
			findings.addAll(result.findings());
		}
		// Sadece kesin hata (RED) deploy'u durdurur, şüphe (YELLOW) rapora yazılır (K14).
		return findings.stream().anyMatch(Finding::isRed) ? VIOLATION : CLEAN;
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
