// P-13.9 – write-tests komutu: boşlukları seçer, test yazdırır, geçenleri klasöre yazar (NFR-CI-09)
package com.muhammedsabri.agent;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmProvider;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.report.WrittenTestsReport;
import com.muhammedsabri.agent.testwriter.Build;
import com.muhammedsabri.agent.testwriter.CodeGap;
import com.muhammedsabri.agent.testwriter.Gap;
import com.muhammedsabri.agent.testwriter.GapFinder;
import com.muhammedsabri.agent.testwriter.RuleGap;
import com.muhammedsabri.agent.testwriter.TestExam;
import com.muhammedsabri.agent.testwriter.TestWriter;
import com.muhammedsabri.agent.testwriter.WrittenTest;

// PR'ı açmaz ve projeyi değiştirmez: yazma izni olan iş, LLM'in kodunu çalıştıran işten ayrıdır.
class WriteTests {

	// Bir çalışmada en fazla 3 test yazılır (K16).
	private static final int WRITTEN = 3;
	// LLM'in önemsiz bulduğu boşluk hak yemez, ama hepsi önemsiz bulunursa da bir yerde durulur.
	private static final int ASKED = 6;
	// Kural boşlukları tek sorudan gelir, anlık bir yoğunluk hepsini yok saydırmasın.
	private static final int FIND_ATTEMPTS = 3;
	private static final int WARNING_LIMIT = 600;
	private static final String TESTS = "src/test/java";
	private static final String FOLDER = TESTS + "/com/muhammedsabri/ai/";

	private final WriteTestsOptions options;
	private final OutputFolder output;
	private final List<LlmProvider> providers;
	private final Build build;
	private final Mask mask;
	private final PrintStream out;

	WriteTests(WriteTestsOptions options, List<LlmProvider> providers, Build build, Mask mask, PrintStream out) {
		this.options = options;
		this.output = new OutputFolder(options.output());
		this.providers = providers;
		this.build = build;
		this.mask = mask;
		this.out = out;
	}

	void run() {
		output.requireEmpty();
		Path project = options.project();
		Requirements requirements = Requirements.read(project.resolve("docs/requirements.md"));
		TestCatalog tests = TestCatalog.read(project.resolve(TESTS));
		ChangedCode changes = ChangedCode.since(project, options.baseSha());
		LlmGateway llm = new LlmGateway(providers, options.maxLlmCalls(), Duration.ofSeconds(options.maxSeconds()));

		List<CodeGap> inCode = GapFinder.onePerClass(GapFinder.all(options.mutations(), project.resolve("src/main/java"), changes));
		MissingTests missing = MissingTests.find(requirements, tests, changes, llm, FIND_ATTEMPTS);
		List<RuleGap> inRules = RuleGap.from(missing, requirements);
		out.println("Boşluklar: " + inCode.size() + " sınıfta fark edilmeyen bozma, " + inRules.size() + " gereksinimde denenmeyen durum"
				+ (missing.note() == null ? "" : " (LLM'e sorulamadı: " + missing.note() + ")"));

		TestExam exam = new TestExam(project, requirements, build);
		TestWriter writer = new TestWriter(project, requirements, tests, llm, exam::take);
		List<WrittenTest> results = new ArrayList<>();
		for (Gap gap : inOrder(inRules, inCode)) {
			if (results.size() == ASKED || results.stream().filter(each -> !each.isSkipped()).count() == WRITTEN) {
				break;
			}
			out.println("Deneniyor: " + gap);
			WrittenTest result = writer.write(gap);
			results.add(result);
			print(result);
		}
		write(results, mask.apply(WrittenTestsReport.markdown(results, llm)));
		results.forEach(this::warn);
	}

	// GitHub bu satırı çalışmanın sayfasında sarı uyarı olarak gösterir. Şüphe, PR açılmasa da görülsün.
	private void warn(WrittenTest result) {
		result.suspicions().forEach(each -> out.println("::warning title=Test yazarı şüphesi::" + Prompts.shorten(mask.apply(
				result.gap() + " | " + each), WARNING_LIMIT).replace("%", "%25").replace("\r", "").replace("\n", " ")));
	}

	// Hiçbir testin denemediği davranış önce gelir. PIT sadece unit testleri çalıştırır, integration'da denenen yeri de boş sayar.
	private static List<Gap> inOrder(List<RuleGap> inRules, List<CodeGap> inCode) {
		List<Gap> gaps = new ArrayList<>(inRules);
		gaps.addAll(inCode);
		return gaps;
	}

	private void print(WrittenTest result) {
		result.attempts().forEach(each -> out.println("  " + each.outcome() + ": " + each.message().replace("\n", " / ")));
		out.println("  " + (result.isPassed() ? "Geçti: " + result.className() + (result.note() == null ? "" : " (" + result.note() + ")") : result.isSkipped() ? "Gerek görülmedi: " + result.note()
				: "Yazılamadı: " + result.note()));
	}

	private void write(List<WrittenTest> results, String report) {
		Map<String, String> files = new LinkedHashMap<>();
		results.stream().filter(WrittenTest::isPassed)
				.forEach(each -> files.put(FOLDER + each.className() + ".java", each.code().strip() + "\n"));
		output.write(files, report, options.summary());
		out.println("Yazıldı: " + files.size() + " test ve " + output);
	}
}
