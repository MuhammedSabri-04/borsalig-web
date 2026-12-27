// P-13.9 – Bir testin sınav sonucu
package com.muhammedsabri.agent.testwriter;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// message: neden geçemediği, LLM'e geri verilir; geçtiyse sınavın kanıtı. closed: testin yakaladığı, daha önce fark edilmeyen
// bozmalar, API testinde boş.
public record ExamResult(Outcome outcome, String message, List<Mutant> closed) {

	private static final Pattern NUMBERS = Pattern
			.compile("expected:\\s*<?(-?\\d+(?:\\.\\d+)?)>?\\s+but was:\\s*<?(-?\\d+(?:\\.\\d+)?)(?![\\d.])");

	public enum Outcome {
		PASSED,
		// Yasak kod, yanlış biçim veya gereksinim numarası. Kod hiç çalıştırılmadı.
		REJECTED,
		NOT_COMPILED,
		// Sağlam kodda kırıldı: ya test yanlış ya da gerçek bir hata bulundu, rapora şüphe olarak yazılır.
		FAILED,
		// Bir geçti bir kaldı, atlandı veya bitmedi.
		UNSTABLE,
		// Kod bozulunca (API testinde: beklenen değer yanlış yapılınca) da geçti, hiçbir şeyi denetlemiyor.
		USELESS
	}

	static ExamResult of(Outcome outcome, String message) {
		return new ExamResult(outcome, message, List.of());
	}

	public boolean isPassed() {
		return outcome == Outcome.PASSED;
	}

	// Beklenen değer tutmadı. Başka bir hatayla (ör. yanlış kurulmuş mock) kırılan test uygulama hakkında bir şey söylemez.
	public boolean isSuspicion() {
		return outcome == Outcome.FAILED && message.lines().anyMatch(line -> line.contains("Assertion") && !isSameNumber(line));
	}

	// "expected:<2.00> but was:<2.0>": değer doğru, karşılaştırma yanlış yazılmış.
	private static boolean isSameNumber(String line) {
		Matcher numbers = NUMBERS.matcher(line);
		return numbers.find() && new BigDecimal(numbers.group(1)).compareTo(new BigDecimal(numbers.group(2))) == 0;
	}
}
