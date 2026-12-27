// P-13.9 – Bir boşluk için LLM'e yazdırılan test
package com.muhammedsabri.agent.testwriter;

import java.util.List;

// code: sınavı geçen test, geçen yoksa null. attempts: bütün denemeler, sırayla. note: test neden yazılamadı; yazıldıysa okuyanın
// bilmesi gereken bir şey, yoksa null.
// isSkipped: LLM boşluğu önemsiz ya da zaten denenmiş buldu, note gerekçesidir.
public record WrittenTest(Gap gap, String className, String code, List<ExamResult> attempts, String note, boolean isSkipped) {

	public boolean isPassed() {
		return code != null;
	}

	// Beklentisi sağlam kodda tutmayan denemeler. Sonraki deneme geçse bile insan bakmalıdır: ya LLM gereksinimi yanlış
	// anladı ya da kod gereksinime uymuyor.
	public List<String> suspicions() {
		return attempts.stream().filter(ExamResult::isSuspicion).map(ExamResult::message).distinct().toList();
	}
}
