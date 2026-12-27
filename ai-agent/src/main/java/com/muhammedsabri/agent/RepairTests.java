// P-13.11 – repair-tests komutu: kırılan testleri ayırır, uygun olanı onarır (NFR-CI-10)
package com.muhammedsabri.agent;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmProvider;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.repair.BrokenFile;
import com.muhammedsabri.agent.repair.BrokenTestFinder;
import com.muhammedsabri.agent.repair.BrokenTestFinder.Found;
import com.muhammedsabri.agent.repair.CauseFinder;
import com.muhammedsabri.agent.repair.CauseFinder.Cause;
import com.muhammedsabri.agent.repair.Repair;
import com.muhammedsabri.agent.repair.RepairExam;
import com.muhammedsabri.agent.repair.RepairPlan;
import com.muhammedsabri.agent.repair.RuleChanges;
import com.muhammedsabri.agent.repair.TestEdits;
import com.muhammedsabri.agent.repair.TestIdChanges;
import com.muhammedsabri.agent.repair.TestIdRepairer;
import com.muhammedsabri.agent.repair.TestRepairer;
import com.muhammedsabri.agent.repair.Verdict;
import com.muhammedsabri.agent.report.BrokenTestsReport;
import com.muhammedsabri.agent.testwriter.Build;

// PR'ı açmaz ve projeyi değiştirmez: yazma izni olan iş, LLM'in kodunu çalıştıran işten ayrıdır.
class RepairTests {

	private static final int WARNING_LIMIT = 600;
	private static final Duration CAUSE_TIME = Duration.ofSeconds(20);

	private final RepairTestsOptions options;
	private final Supplier<List<LlmProvider>> providers;
	private final Build build;
	private final Mask mask;
	private final PrintStream out;

	RepairTests(RepairTestsOptions options, Supplier<List<LlmProvider>> providers, Build build, Mask mask, PrintStream out) {
		this.options = options;
		this.providers = providers;
		this.build = build;
		this.mask = mask;
		this.out = out;
	}

	void run() {
		OutputFolder output = new OutputFolder(options.output());
		output.requireEmpty();
		Path project = options.project();
		Requirements requirements = Requirements.read(project.resolve(RuleChanges.FILE));
		RuleChanges ruleChanges = RuleChanges.since(project, options.baseSha(), requirements);
		ChangedCode changes = ChangedCode.since(project, options.baseSha());
		TestIdChanges ids = TestIdChanges.since(project, options.baseSha());

		Found found = new BrokenTestFinder(project, build, ruleChanges, ids).find(options.reports(), options.evidence());
		RepairPlan plan = RepairPlan.of(project, found, ruleChanges, ids, new TestEdits(project, options.baseSha()));
		List<Verdict> verdicts = plan.verdicts();
		BrokenTestsReport.lines(verdicts).forEach(out::println);

		// Durumlar LLM'siz ayrıldı. Anahtar geçersizse de rapora yazılırlar.
		LlmGateway llm = null;
		Cause cause = null;
		List<Repair> repairs = new ArrayList<>(plan.skipped());
		if (!verdicts.isEmpty()) {
			try {
				llm = new LlmGateway(providers.get(), options.maxLlmCalls(), Duration.ofSeconds(options.maxSeconds()));
			} catch (AgentException e) {
				out.println("LLM kullanılamadı: " + e.getMessage());
				cause = plan.untouched().isEmpty() ? null : new Cause("", e.getMessage());
				Stream.concat(plan.renamed().stream(), plan.jobs().stream().flatMap(List::stream))
						.forEach(file -> repairs.add(Repair.failed(file, "LLM kullanılamadı: " + e.getMessage())));
			}
		}
		if (llm != null) {
			// Onarım bütün hakkı kullansaydı olası neden sorulamazdı.
			llm.reserve(1, CAUSE_TIME);
			RepairExam exam = new RepairExam(project, build);
			if (!plan.renamed().isEmpty()) {
				out.println("Kimlikleri düzeltiliyor: " + namesOf(plan.renamed()));
				repairs.addAll(new TestIdRepairer(ids, mask, llm, exam::take).repair(plan.renamed()));
			}
			TestRepairer repairer = new TestRepairer(project, requirements, ruleChanges, changes, ids, llm, exam::take);
			for (List<BrokenFile> job : plan.jobs()) {
				out.println("Onarılıyor: " + namesOf(job));
				repairs.addAll(repairer.repair(job));
			}
			llm.reserve(0, Duration.ZERO);
			List<Repair> suspects = repairs.stream().filter(Repair::isCodeSuspect).toList();
			if (!plan.untouched().isEmpty() || !suspects.isEmpty()) {
				cause = new CauseFinder(requirements, changes, ids, mask).explain(plan.untouched(), suspects, llm);
			}
		}
		repairs.stream().collect(Collectors.groupingBy(each -> (each.isDone() ? "Onarıldı, " : "Onarılamadı, ") + each.note(),
				LinkedHashMap::new, Collectors.mapping(each -> each.file().name(), Collectors.joining(", "))))
				.forEach((result, names) -> out.println("  " + names + ": " + result.replace("\n", " / ")));
		if (cause != null) {
			out.println("Olası neden (LLM'in yorumu): " + (cause.note() == null ? cause.text() : "sorulamadı, " + cause.note()));
		}

		boolean isCodeChanged = !changes.diff().isBlank() || !ids.diff().isBlank();
		Map<String, String> files = new LinkedHashMap<>();
		repairs.stream().filter(Repair::isDone).forEach(each -> files
				.put(project.relativize(each.file().file()).toString().replace('\\', '/'), each.code()));
		output.write(files, mask.apply(BrokenTestsReport.markdown(verdicts, found, ruleChanges.note(), isCodeChanged, cause, repairs, llm)),
				options.summary());
		out.println("Yazıldı: " + files.size() + " onarılmış test ve " + output);
		warn(verdicts, cause, repairs);
	}

	private static String namesOf(List<BrokenFile> files) {
		return files.stream().map(BrokenFile::name).collect(Collectors.joining(", "));
	}

	// GitHub bu satırı çalışmanın sayfasında sarı uyarı olarak gösterir.
	private void warn(List<Verdict> verdicts, Cause cause, List<Repair> repairs) {
		if (!verdicts.isEmpty()) {
			long repaired = repairs.stream().filter(Repair::isDone).count();
			String text = BrokenTestsReport.summary(verdicts) + (repaired == 0 ? "" : ", " + repaired + " dosya onarıldı")
					+ (repairs.stream().anyMatch(Repair::isCodeSuspect) ? ", onarılınca da kırılıyor: kod bozulmuş olabilir" : "")
					+ (cause == null || cause.note() != null ? "" : ". Olası neden: " + cause.text());
			out.println("::warning title=Kırılan test::" + Prompts.shorten(mask.apply(text), WARNING_LIMIT).replace("%", "%25")
					.replace("\r", "").replace("\n", " "));
		}
	}
}
