// P-13.6 – ai-report.json ve GitHub özet sayfası (NFR-CI-08), P-13.9 – test yazarının raporuyla ortak parçalar
package com.muhammedsabri.agent.report;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.muhammedsabri.agent.analysis.LogAnalyst.Case;
import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.explore.GoalResult;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmUsage;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.scenario.ScenarioResult;

public class ReportWriter {

	// GitHub özet sayfası 1 MB'tan büyük metni göstermez. Bütün adımlar ai-report.json'dadır.
	private static final int DETAIL_LINES = 40;

	private final Mask mask;

	public ReportWriter(Mask mask) {
		this.mask = mask;
	}

	// summary null olabilir. Sonuna eklenir: GITHUB_STEP_SUMMARY'ye aşamanın başka adımları da yazar.
	public void write(Report report, int exitCode, Path json, Path summary) throws IOException {
		Files.writeString(json, mask.apply(Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(json(report, exitCode))));
		if (summary != null) {
			Files.writeString(summary, mask.apply(markdown(report)), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
	}

	private static Map<String, Object> json(Report report, int exitCode) {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("verdict", report.verdict());
		json.put("exitCode", exitCode);
		json.put("failure", report.failure);
		json.put("aiUnavailable", report.unavailable());
		json.put("millis", report.millis());
		json.put("changedAreas", report.changes == null ? null : report.changes.areas());
		json.put("changesUnknown", report.changes == null ? null : report.changes.note());
		json.put("red", findings(report.redCases()));
		json.put("yellow", findings(report.yellowCases()));
		json.put("diagnosis", report.diagnosis());
		json.put("scenarios", report.scenarios());
		json.put("goals", report.goals());
		json.put("untriedGoals", report.exploration == null ? List.of() : report.exploration.untried());
		json.put("explorationStopped", report.exploration == null ? null : report.exploration.stopped());
		json.put("missingTests", report.missingTests());
		json.put("models", report.llm == null ? List.of() : report.llm.usage());
		json.put("abandonedModels", report.llm == null ? List.of() : report.llm.events());
		return json;
	}

	private static List<Map<String, Object>> findings(List<Case> cases) {
		return cases.stream().map(each -> Map.<String, Object>of("where", each.where(), "findings", each.findings())).toList();
	}

	String markdown(Report report) {
		StringBuilder page = new StringBuilder();
		if (report.unavailable() != null) {
			page.append("> ⚠️ **AI keşfi yapılamadı:** ").append(text(report.unavailable()))
					.append(". Kararı sabit senaryolar ve hakem verdi.\n\n");
		}
		page.append("## ").append(report.verdict()).append("\n\n");
		if (report.failure != null) {
			page.append("**Neden bitiremedi:** ").append(text(report.failure)).append("\n\n");
		}
		page.append(numbers(report)).append("\n\n");
		red(page, report);
		yellow(page, report);
		scenarios(page, report.scenarios());
		goals(page, report);
		missingTests(page, report.missingTests());
		if (report.llm != null) {
			models(page, report.llm);
		}
		return page.toString();
	}

	private static String numbers(Report report) {
		long requests = Stream.concat(report.scenarios().stream().map(ScenarioResult::steps),
				report.goals().stream().map(GoalResult::steps)).mapToLong(List::size).sum();
		return report.scenarios().size() + " sabit senaryo, " + report.goals().size() + " AI hedefi, " + requests + " istek, "
				+ seconds(report.millis());
	}

	private static void red(StringBuilder page, Report report) {
		if (report.redCases().isEmpty()) {
			return;
		}
		page.append("### 🔴 Kesin hatalar\n\nJava denetimi buldu, deploy'u bunlar durdurur.\n\n");
		findings(page, report.redCases());
		if (report.diagnosis() != null) {
			page.append(report.diagnosis().note() == null
					? "**Olası neden (LLM'in yorumu, kanıt değildir):** " + text(report.diagnosis().cause())
					: "**Olası neden:** LLM'e sorulamadı, " + text(report.diagnosis().note())).append("\n\n");
			details(page, "Uygulamanın o andaki logu", report.diagnosis().log().isEmpty()
					? List.of("Bu adımlarda loga bir şey yazılmamış.") : report.diagnosis().log());
		}
		for (Case each : report.redCases()) {
			details(page, "Tekrar üretmek için adımlar: " + each.where(), last(each.steps().stream().map(Step::toString).toList()));
		}
	}

	private static void yellow(StringBuilder page, Report report) {
		if (!report.yellowCases().isEmpty()) {
			page.append("### 🟡 Şüpheler\n\nLLM bildirdi, Java doğrulamadı. Deploy'u durdurmaz, bir insan bakmalı.\n\n");
			findings(page, report.yellowCases());
		}
	}

	private static void findings(StringBuilder page, List<Case> cases) {
		page.append("| Nerede | Kural | Beklenen | Görülen | Hangi istekten sonra | Tekrar |\n|---|---|---|---|---|---|\n");
		for (Case each : cases) {
			for (Finding finding : each.findings()) {
				row(page, each.where(), finding.rule(), finding.expected(), finding.actual(), finding.after(),
						finding.repeat() == null ? "–" : finding.repeat());
			}
		}
		page.append('\n');
	}

	private static void scenarios(StringBuilder page, List<ScenarioResult> scenarios) {
		if (scenarios.isEmpty()) {
			return;
		}
		page.append("### Sabit senaryolar\n\n| | Senaryo | Kurallar | İstek | Süre |\n|---|---|---|---|---|\n");
		scenarios.forEach(each -> row(page, each.isRed() ? "❌" : "✅", each.name(), String.join(", ", each.rules()),
				String.valueOf(each.steps().size()), seconds(each.millis())));
		page.append('\n');
	}

	private static void goals(StringBuilder page, Report report) {
		if (report.goals().isEmpty() && report.exploration == null) {
			return;
		}
		page.append("### AI ajanının denedikleri\n\n");
		if (report.changes.note() != null) {
			page.append("Son değişiklik bilinmiyor: ").append(text(report.changes.note())).append("\n\n");
		} else if (!report.changes.areas().isEmpty()) {
			page.append("Son yeşil çalışmadan bu yana kodu değişen alanlar: ")
					.append(String.join(", ", report.changes.areas())).append("\n\n");
		}
		for (GoalResult each : report.goals()) {
			page.append("**").append(each.isRed() ? "❌" : each.findings().isEmpty() ? "✅" : "🟡").append(' ')
					.append(text(each.goal().requirement().toString())).append("** (").append(each.end()).append(", ")
					.append(each.steps().size()).append(" istek, ").append(seconds(each.millis())).append(")\n\n")
					.append("Hedef: ").append(text(each.goal().attempt())).append("\n\n");
			if (!each.conclusion().isEmpty()) {
				page.append("Ajanın yorumu (kanıt değildir, yaptığı aşağıdadır): ").append(text(each.conclusion())).append("\n\n");
			}
			details(page, each.calls().size() + " araç çağrısı ve cevapları", last(each.calls().stream().map(Object::toString).toList()));
		}
		if (report.exploration == null) {
			return;
		}
		if (report.exploration.stopped() != null) {
			page.append("Keşif durdu: ").append(text(report.exploration.stopped())).append("\n\n");
		}
		if (!report.exploration.untried().isEmpty()) {
			page.append("Sırası gelmeyen hedefler: ").append(report.exploration.untried().stream()
					.map(goal -> text(goal.requirement().toString())).collect(Collectors.joining("; "))).append("\n\n");
		}
	}

	private static void missingTests(StringBuilder page, MissingTests missing) {
		if (missing == null) {
			return;
		}
		page.append("### Eksik testler\n\n");
		page.append("- Hiçbir testin adında geçmeyen gereksinim: ").append(orNone(missing.untested())).append('\n');
		page.append("- Adında gereksinim numarası olmayan test: ").append(missing.unnumbered().size()).append("\n\n");
		if (!missing.unnumbered().isEmpty()) {
			details(page, "Numarasız testler", missing.unnumbered());
		}
		if (missing.note() != null) {
			page.append("Denenmeyen durumlar aranamadı: ").append(text(missing.note())).append("\n\n");
		} else if (missing.gaps().isEmpty()) {
			page.append("Testleri okuyan LLM denenmeyen bir durum bulamadı.\n\n");
		} else {
			page.append("Testleri okuyan LLM'in önerileri, eklemeden önce kontrol edilmeli:\n\n")
					.append("| Gereksinim | Kriterdeki cümle | Denenmeyen durum |\n|---|---|---|\n");
			missing.gaps().forEach(gap -> row(page, gap.requirement(), gap.quote(), gap.missing().isEmpty() ? "–" : gap.missing()));
			page.append('\n');
		}
	}

	static void models(StringBuilder page, LlmGateway llm) {
		page.append("### Kullanılan modeller\n\n| Model | İstek | Giden token | Gelen token |\n|---|---|---|---|\n");
		for (LlmUsage each : llm.usage()) {
			row(page, each.provider() + " (" + each.model() + ")", String.valueOf(each.calls()),
					String.valueOf(each.inputTokens()), String.valueOf(each.outputTokens()));
		}
		page.append('\n');
		llm.events().forEach(event -> page.append("Bırakılan model: ").append(text(event)).append("\n\n"));
	}

	static void row(StringBuilder page, String... cells) {
		page.append("| ").append(Stream.of(cells).map(ReportWriter::text).collect(Collectors.joining(" | "))).append(" |\n");
	}

	private static void details(StringBuilder page, String title, Collection<String> lines) {
		// Metnin içindeki ``` kod bloğunu erken kapatırdı.
		page.append("<details><summary>").append(text(title)).append("</summary>\n\n```text\n")
				.append(String.join("\n", lines).replace("```", "'''")).append("\n```\n\n</details>\n\n");
	}

	private static List<String> last(List<String> lines) {
		int skipped = lines.size() - DETAIL_LINES;
		return skipped <= 0 ? lines : Stream.concat(Stream.of("… önceki " + skipped + " satır ai-report.json'da"),
				lines.stream().skip(skipped)).toList();
	}

	private static String orNone(List<String> items) {
		return items.isEmpty() ? "yok" : text(String.join("; ", items));
	}

	private static String seconds(long millis) {
		return String.format(Locale.of("tr"), "%.1f sn", millis / 1000.0);
	}

	// LLM'den ve uygulamadan gelen metin: tabloyu bölmesin, HTML sayılmasın.
	private static String text(String value) {
		return value.replaceAll("\\s+", " ").strip().replace("|", "\\|").replace("<", "&lt;");
	}
}
