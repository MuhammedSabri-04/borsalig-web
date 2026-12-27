// P-13.11 – Onarılan testlerin sınav sonucu
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.Map;

// message: geçtiyse sınavın kanıtı, durduysa nedeni. problems: LLM'e geri verilecekler, dosyasına göre.
public record RepairResult(Step step, String message, Map<Path, String> problems) {

	public enum Step {
		PASSED,
		// Onarımın hatası, LLM düzeltebilir.
		RETRY,
		// Sınav tamamlanamadı, LLM düzeltemez.
		STOP,
		// Beklenti tutmadı. LLM'e bir hak daha verilseydi testi kodun verdiği sonuca uydururdu.
		CODE_SUSPECT
	}

	static RepairResult passed(String proof) {
		return new RepairResult(Step.PASSED, proof, Map.of());
	}

	static RepairResult retry(Map<Path, String> problems) {
		return new RepairResult(Step.RETRY, String.join("\n", problems.values()), problems);
	}

	static RepairResult codeSuspect(String failures) {
		return new RepairResult(Step.CODE_SUSPECT, failures, Map.of());
	}

	static RepairResult stop(String reason) {
		return new RepairResult(Step.STOP, reason, Map.of());
	}
}
