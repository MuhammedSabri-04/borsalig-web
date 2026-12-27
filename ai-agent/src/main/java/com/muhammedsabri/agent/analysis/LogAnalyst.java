// P-13.6 – Kesin hatanın log satırları ve olası nedeni (NFR-CI-08)
package com.muhammedsabri.agent.analysis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.referee.Finding;

public class LogAnalyst {

	// Hatanın bulunduğu senaryo ya da hedef. rules: denediği gereksinimler, hangi değişikliğe bakılacağını söyler.
	public record Case(String where, List<String> rules, List<Finding> findings, List<Step> steps) {
	}

	// cause: LLM'in tahmini, sorulamadıysa boş. note: neden sorulamadığı, sorulduysa null. log: o adımların log satırları.
	public record Diagnosis(String cause, String note, List<String> log) {
	}

	private static final int CASES = 3;
	private static final int STEPS = 10;
	private static final int STEP_LIMIT = 250;
	private static final int LOG_LINES = 40;
	private static final int LOG_LINE_LIMIT = 300;
	private static final int DIFF_LIMIT = 6_000;
	private static final int CAUSE_LIMIT = 1_000;
	private static final int AFTER_STEP = 300;

	// Spring Boot'un log satırı zamanla başlar. Zamansız satır (yığın izi) öncekinin devamıdır.
	private static final Pattern RECORD = Pattern
			.compile("(\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d+(?:Z|[+-]\\d\\d:\\d\\d))\\s.*");
	private static final Pattern STACK_LINE = Pattern.compile("\\s+(?:at |\\.\\.\\. \\d+ ).*");
	private static final String OUR_CODE = "com.muhammedsabri.";

	private final Path log;
	private final ChangedCode changes;
	private final Mask mask;

	// log: uygulamanın log dosyası, verilmediyse null.
	public LogAnalyst(Path log, ChangedCode changes, Mask mask) {
		this.log = log;
		this.changes = changes;
		this.mask = mask;
	}

	// Hepsi tek soruda sorulur: aynı bozuk satır çoğu zaman birkaç senaryoyu birden kırar.
	public Diagnosis explain(List<Case> cases, LlmGateway llm) {
		List<String> lines = linesOf(cases);
		try {
			String cause = llm.ask(Prompts.CAUSE, question(cases, lines)).text();
			if (cause == null || cause.isBlank()) {
				return new Diagnosis("", "LLM boş cevap verdi", lines);
			}
			return new Diagnosis(Prompts.shorten(cause.strip().replaceAll("\\s+", " "), CAUSE_LIMIT), null, lines);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
			return new Diagnosis("", e.getMessage(), lines);
		}
	}

	private String question(List<Case> cases, List<String> lines) {
		StringBuilder found = new StringBuilder();
		Set<String> areas = new LinkedHashSet<>();
		for (Case each : cases.stream().limit(CASES).toList()) {
			found.append(each.where()).append('\n');
			each.findings().forEach(finding -> found.append(finding).append('\n'));
			found.append("Son adımlar:\n");
			each.steps().subList(Math.max(0, each.steps().size() - STEPS), each.steps().size())
					.forEach(step -> found.append(describe(step)).append('\n'));
			each.rules().forEach(rule -> areas.add(rule.replaceAll("^N?FR-|-\\d+$", "")));
		}
		String logText = log == null ? "Log dosyası verilmedi"
				: lines.isEmpty() ? "Uygulama bu adımlarda loga hiçbir şey yazmadı" : String.join("\n", lines);
		return mask.apply(Prompts.cause(found.toString(), logText, Prompts.shorten(changes.diffStartingWith(areas), DIFF_LIMIT)));
	}

	private static String describe(Step step) {
		return Prompts.shorten(step + (step.body() == null ? "" : " gövde: " + step.body()) + " cevap: " + step.response(),
				STEP_LIMIT);
	}

	private List<String> linesOf(List<Case> cases) {
		if (log == null) {
			return List.of();
		}
		List<String> all;
		try {
			// Bozuk bir karakter bütün logu okunmaz yapmasın.
			all = new String(Files.readAllBytes(log), StandardCharsets.UTF_8).lines().toList();
		} catch (IOException e) {
			return List.of("Log okunamadı: " + log);
		}
		List<Step> steps = cases.stream().flatMap(LogAnalyst::brokenSteps).toList();
		List<String> lines = new ArrayList<>();
		boolean inside = false;
		for (String line : all) {
			Matcher record = RECORD.matcher(line);
			if (record.matches()) {
				Instant time = OffsetDateTime.parse(record.group(1)).toInstant();
				inside = steps.stream().anyMatch(step -> isDuring(step, time));
			}
			// Çerçevenin satırları izi uzatır, hatanın yerini projenin satırları gösterir.
			if (inside && !line.isBlank() && (!STACK_LINE.matcher(line).matches() || line.contains(OUR_CODE))) {
				lines.add(Prompts.shorten(mask.apply(line), LOG_LINE_LIMIT));
			}
		}
		return List.copyOf(lines.subList(0, Math.min(lines.size(), LOG_LINES)));
	}

	// Bulgu, hangi istekten sonra görüldüğünü metin olarak saklar. 5xx dönen istek ondan önce de olabilir.
	private static Stream<Step> brokenSteps(Case each) {
		return each.steps().stream().filter(step -> step.status() >= 500
				|| each.findings().stream().anyMatch(finding -> step.toString().equals(finding.after())));
	}

	// Log milisaniyeye yuvarlanır. Hakem adımdan hemen sonra okur, hata onun isteğinde de çıkmış olabilir.
	private static boolean isDuring(Step step, Instant time) {
		Instant start = Instant.parse(step.at());
		return !time.isBefore(start.minusMillis(5)) && !time.isAfter(start.plusMillis(step.millis() + AFTER_STEP));
	}
}
