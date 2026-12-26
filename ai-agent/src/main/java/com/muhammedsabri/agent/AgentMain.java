// P-13.1 – Ajanın giriş noktası ve çıkış kodları, P-13.2 – başlangıç durumunun denetimi
package com.muhammedsabri.agent;

import java.io.PrintStream;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.referee.Referee;

public class AgentMain {

	// Pipeline sonucu bu koddan okur: 0 dışındaki her kod aşamayı kırar ve deploy'u durdurur (NFR-CI-06).
	static final int CLEAN = 0;
	static final int VIOLATION = 1;
	static final int FAILED = 2;

	private static final int INVESTORS = 2;

	private final Map<String, String> env;
	private final PrintStream out;

	AgentMain(Map<String, String> env, PrintStream out) {
		this.env = env;
		this.out = out;
	}

	public static void main(String[] args) {
		System.exit(new AgentMain(System.getenv(), System.out).run(args));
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
		World world = World.start(options.target(), requiredEnv("TEST_USER_PASSWORD"), INVESTORS);
		out.println("Uygulama hazır: saat, fiyatlar ve " + world.investors().size() + " yeni yatırımcı ayarlandı.");
		return report(new Referee(world).audit());
	}

	private int report(List<Finding> findings) {
		findings.forEach(out::println);
		// Sadece kesin hata (RED) deploy'u durdurur, şüphe (YELLOW) rapora yazılır (K14).
		return findings.stream().anyMatch(Finding::isRed) ? VIOLATION : CLEAN;
	}

	private String requiredEnv(String name) {
		String value = env.get(name);
		if (value == null || value.isBlank()) {
			throw new AgentException(name + " ortam değişkeni eksik");
		}
		return value;
	}
}
