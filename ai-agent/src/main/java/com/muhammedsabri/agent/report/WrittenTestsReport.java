// P-13.9 – Yazılan testlerin raporu, PR'ın açıklaması da budur
package com.muhammedsabri.agent.report;

import java.util.List;

import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.testwriter.RuleGap;
import com.muhammedsabri.agent.testwriter.WrittenTest;

public final class WrittenTestsReport {

	private WrittenTestsReport() {
	}

	public static String markdown(List<WrittenTest> results, LlmGateway llm) {
		StringBuilder page = new StringBuilder("## AI ajanının yazdığı testler\n\n");
		List<WrittenTest> passed = results.stream().filter(WrittenTest::isPassed).toList();
		if (passed.isEmpty()) {
			page.append("Bu çalışmada sınavı geçen test yok.\n\n");
		} else {
			page.append("Testleri LLM yazdı, Java sınadı: derlendi, sağlam kodda 3 kez üst üste geçti, bozulunca kırıldı. ")
					.append("Birleştirmeden önce beklenen değerlerin gereksinimde yazdığını kontrol et.\n\n")
					.append("| Test | Tür | Kapattığı boşluk | Sınav |\n|---|---|---|---|\n");
			passed.forEach(each -> ReportWriter.row(page, each.className(), isApi(each) ? "API" : "Unit",
					each.gap().closedBy(each.attempts().getLast()) + (each.note() == null ? "" : ", " + each.note()), each.attempts().getLast().message()));
			page.append('\n');
			if (passed.stream().anyMatch(WrittenTestsReport::isApi)) {
				page.append("API testinin boşluğunu LLM önerdi. Sınav denetimlerin çalıştığını gösterir, doğru durumu denediğini ")
						.append("göstermez.\n\n");
			}
		}
		suspicions(page, results.stream().filter(each -> !each.suspicions().isEmpty()).toList());
		notWritten(page, "### Yazılamayanlar", results.stream().filter(each -> !each.isPassed() && !each.isSkipped()).toList());
		notWritten(page, "### LLM'in gerek görmedikleri", results.stream().filter(WrittenTest::isSkipped).toList());
		ReportWriter.models(page, llm);
		// PR'daki "@Test" yazısı o adlı GitHub kullanıcısına bildirim gönderirdi. Araya görünmeyen bir karakter konur.
		return page.toString().replace("@", "@\u200B");
	}

	private static boolean isApi(WrittenTest test) {
		return test.gap() instanceof RuleGap;
	}

	private static void suspicions(StringBuilder page, List<WrittenTest> tests) {
		if (tests.isEmpty()) {
			return;
		}
		page.append("### 🟡 Şüpheler\n\nLLM'in gereksinimden çıkardığı beklenti sağlam kodda tutmadı. Ya LLM yanlış anladı ya da kod ")
				.append("gereksinime uymuyor, bir insan bakmalı.\n\n| Boşluk | Tutmayan beklenti |\n|---|---|\n");
		tests.forEach(test -> test.suspicions()
				.forEach(each -> ReportWriter.row(page, test.gap().toString(), each.replaceFirst("^[^\\n]*\\n", ""))));
		page.append('\n');
	}

	private static void notWritten(StringBuilder page, String title, List<WrittenTest> tests) {
		if (tests.isEmpty()) {
			return;
		}
		page.append(title).append("\n\n| Boşluk | Neden | Son deneme |\n|---|---|---|\n");
		tests.forEach(test -> ReportWriter.row(page, test.gap().toString(), test.note(), test.attempts().isEmpty() ? "–"
				: test.attempts().getLast().outcome() + ": " + test.attempts().getLast().message()));
		page.append('\n');
	}
}
