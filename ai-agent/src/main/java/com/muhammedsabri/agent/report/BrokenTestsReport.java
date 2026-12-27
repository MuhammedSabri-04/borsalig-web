// P-13.11 – Kırılan testlerin raporu, onarım PR'ının açıklaması da budur
package com.muhammedsabri.agent.report;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.repair.BrokenTestFinder.Found;
import com.muhammedsabri.agent.repair.CauseFinder.Cause;
import com.muhammedsabri.agent.repair.Repair;
import com.muhammedsabri.agent.repair.State;
import com.muhammedsabri.agent.repair.Verdict;

public final class BrokenTestsReport {

	private static final int NAMES = 5;
	private static final int FAILURE_LIMIT = 400;
	private static final int EDIT_LIMIT = 2_000;

	private BrokenTestsReport() {
	}

	// note: gereksinimin eski metni neden okunamadı, okunduysa null. isCodeChanged: uygulama ya da arayüz kodu da değişti mi.
	// cause: teste dokunulmayanların nedeni, yoksa null. llm: hiç sorulmadıysa null.
	public static String markdown(List<Verdict> verdicts, Found found, String note, boolean isCodeChanged, Cause cause,
			List<Repair> repairs, LlmGateway llm) {
		StringBuilder page = new StringBuilder("## Kırılan testler\n\n");
		if (verdicts.isEmpty()) {
			page.append("Kırılan test bulunamadı: proje derleniyor ve raporlarda kırılan test yok. Aşama başka bir nedenle durmuş.\n\n");
			return page.toString();
		}
		page.append(summary(verdicts)).append(". Pipeline kırmızı kalır, deploy yapılmaz.\n\n");
		if (note != null) {
			page.append("Gereksinimlerin eski metni okunamadı (").append(ReportWriter.text(note))
					.append("). \"Gereksinim değişmiş\" durumu bu çalışmada ayrılamaz.\n\n");
		}
		page.append("| Durum | Test | Hata |\n|---|---|---|\n");
		groups(verdicts).values().forEach(group -> ReportWriter.row(page, iconOf(group.getFirst().state()) + " " + group.getFirst().state(),
				names(group), Prompts.shorten(group.getFirst().broken().failure(), FAILURE_LIMIT)));
		page.append('\n');
		if (!found.others().isEmpty()) {
			page.append("Bunlar da kırıldı, ayrılmadı: ").append(ReportWriter.text(String.join(", ", found.others()))).append("\n\n");
		}
		if (!found.untried().isEmpty()) {
			page.append("Aynı gereksinimin bu testleri denenmedi (sınır aşıldı ya da sayfalar derlenmemiş): ")
					.append(ReportWriter.text(String.join(", ", found.untried()))).append("\n\n");
		}
		edits(page, verdicts, isCodeChanged);
		cause(page, cause);
		repairs(page, repairs);
		if (llm != null) {
			ReportWriter.models(page, llm);
		}
		// PR'daki "@Test" yazısı o adlı GitHub kullanıcısına bildirim gönderirdi. Araya görünmeyen bir karakter konur.
		return page.toString().replace("@", "@\u200B");
	}

	public static String summary(List<Verdict> verdicts) {
		Map<State, Long> counts = verdicts.stream().collect(Collectors.groupingBy(Verdict::state, LinkedHashMap::new, Collectors.counting()));
		return counts.entrySet().stream().map(each -> each.getValue() + " " + each.getKey().toString().toLowerCase(Locale.of("tr")))
				.collect(Collectors.joining(", "));
	}

	// Ekrana yazılacak satırlar: "Kod bozulmuş: OrderServiceImplTest: alim, satis".
	public static List<String> lines(List<Verdict> verdicts) {
		return groups(verdicts).values().stream().map(group -> group.getFirst().state() + ": " + names(group)).toList();
	}

	// Aynı sınıfın aynı durumdaki testleri tek satırda.
	private static Map<String, List<Verdict>> groups(List<Verdict> verdicts) {
		return verdicts.stream().collect(Collectors.groupingBy(each -> each.state().name() + each.broken().test().file(),
				LinkedHashMap::new, Collectors.toList()));
	}

	private static String names(List<Verdict> group) {
		String names = group.stream().limit(NAMES).map(each -> each.broken().test().method()).filter(each -> !each.isEmpty())
				.collect(Collectors.joining(", "));
		return group.getFirst().broken().test().className() + (names.isEmpty() ? "" : ": " + names)
				+ (group.size() > NAMES ? " ve " + (group.size() - NAMES) + " test daha" : "");
	}

	private static String iconOf(State state) {
		return switch (state) {
			case UNSTABLE -> "🟡";
			case CODE_BROKEN -> "🔴";
			case TEST_CHANGED -> "✏️";
			case TEST_OUTDATED, RULE_CHANGED -> "🔧";
		};
	}

	private static void edits(StringBuilder page, List<Verdict> verdicts, boolean isCodeChanged) {
		// Ortak bir satır birden çok testi kırabilir, farkı bir kez gösterilir.
		Map<String, List<Verdict>> edits = verdicts.stream().filter(each -> !each.edit().isEmpty())
				.collect(Collectors.groupingBy(each -> each.edit() + each.broken().test().file(), LinkedHashMap::new, Collectors.toList()));
		if (edits.isEmpty()) {
			return;
		}
		page.append("### Değişen testler\n\nBu testler son yeşil çalışmadan bu yana düzenlenmiş ya da yeni eklenmiş. Ajan onlara dokunmadı. ")
				.append(isCodeChanged ? "Uygulama kodu da değişti: hangisinin yanlış olduğuna gereksinime bakarak karar ver.\n\n"
						: "Uygulama kodu (`src/main`, `frontend/src`) aynı, neden büyük olasılıkla testteki değişiklik.\n\n");
		edits.values().forEach(group -> page.append("**").append(ReportWriter.text(names(group))).append("**\n\n```diff\n")
				.append(Prompts.shorten(group.getFirst().edit().strip(), EDIT_LIMIT).replace("```", "'''")).append("\n```\n\n"));
	}

	private static void cause(StringBuilder page, Cause cause) {
		if (cause != null) {
			page.append("### Olası neden\n\n").append(cause.note() == null
					? ReportWriter.text(cause.text()) + "\n\nBu LLM'in yorumudur, kanıt değildir.\n\n"
					: "LLM'e sorulamadı: " + ReportWriter.text(cause.note()) + "\n\n");
		}
	}

	// LLM bazen değişmeyen satırları da gönderir. PR'a bakan sadece değişeni görmeli.
	private static void changedLines(StringBuilder page, String sign, String text, String other) {
		List<String> same = other.lines().map(String::strip).toList();
		text.lines().map(String::strip).filter(line -> !same.contains(line))
				// Metnin içindeki ``` bloğu erken kapatırdı.
				.forEach(line -> page.append(sign).append(line.replace("```", "'''")).append('\n'));
	}

	private static void repairs(StringBuilder page, List<Repair> repairs) {
		List<Repair> done = repairs.stream().filter(Repair::isDone).toList();
		if (!done.isEmpty()) {
			page.append("### Onarılan testler\n\nDeğişikliği LLM önerdi, Java sınadı. Gereksinimi değişmeyen testin beklenen sonucu ")
					.append("aynıdır, bunu Java denetledi.\n\n");
			for (Repair each : done) {
				page.append("**").append(ReportWriter.text(each.file().name())).append("** (")
						.append(each.file().state().toString().toLowerCase(Locale.of("tr"))).append("): ")
						.append(ReportWriter.text(each.explanation())).append("\n\nSınav: ").append(ReportWriter.text(each.note()))
						.append("\n\n```diff\n");
				each.edits().forEach(edit -> {
					changedLines(page, "- ", edit.before(), edit.after());
					changedLines(page, "+ ", edit.after(), edit.before());
				});
				page.append("```\n\n");
			}
		}
		List<Repair> failed = repairs.stream().filter(each -> !each.isDone()).toList();
		if (!failed.isEmpty()) {
			page.append("### Onarılamayan testler\n\n| Test | Neden |\n|---|---|\n");
			// Birlikte onarılan dosyaların nedeni aynıdır.
			failed.stream().collect(Collectors.groupingBy(Repair::note, LinkedHashMap::new,
					Collectors.mapping(each -> each.file().name(), Collectors.joining(", "))))
					.forEach((note, names) -> ReportWriter.row(page, names, note));
			page.append('\n');
		}
	}
}
