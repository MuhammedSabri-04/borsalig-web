// P-13.11 – Teste dokunulmayan kırılmaların olası nedenini LLM'e sorar
package com.muhammedsabri.agent.repair;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.Mask;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;
import com.muhammedsabri.agent.repair.BrokenFile.Type;

public record CauseFinder(Requirements requirements, ChangedCode changes, TestIdChanges ids, Mask mask) {

	// text: LLM'in tahmini, sorulamadıysa boş. note: neden sorulamadığı, sorulduysa null.
	public record Cause(String text, String note) {
	}

	private static final int TESTS = 5;
	private static final int CODE_LIMIT = 2_500;
	private static final int DIFF_LIMIT = 12_000;
	private static final int CAUSE_LIMIT = 1_000;

	// Hepsi tek soruda sorulur: aynı bozuk satır çoğu zaman birkaç testi birden kırar.
	// suspects: onarılınca beklentisi tutmayan testler, onlarda da hata koddadır.
	public Cause explain(List<Verdict> verdicts, List<Repair> suspects, LlmGateway llm) {
		try {
			String cause = llm.ask(Prompts.BROKEN_TESTS, question(verdicts, suspects)).text();
			return cause == null || cause.isBlank() ? new Cause("", "LLM boş cevap verdi")
					: new Cause(Prompts.shorten(cause.strip().replaceAll("\\s+", " "), CAUSE_LIMIT), null);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed | AgentException e) {
			return new Cause("", e.getMessage());
		}
	}

	private String question(List<Verdict> verdicts, List<Repair> suspects) {
		List<BrokenTest> tests = verdicts.stream().limit(TESTS).map(Verdict::broken).toList();
		String broken = verdicts.stream().limit(TESTS)
				.map(each -> each.state() + ": " + each.broken().name() + " (" + each.broken().test().displayName() + ")\n"
						+ each.broken().failure() + (each.edit().isEmpty() ? "" : "\nTestin bu değişiklikte değişen satırları:\n" + each.edit()))
				.collect(Collectors.joining("\n\n"))
				+ suspects.stream().map(Repair::note).distinct().map(note -> "\n\n" + note).collect(Collectors.joining());
		Set<String> rules = Stream.concat(tests.stream(), suspects.stream().flatMap(each -> Stream
				.concat(each.file().outdated().stream(), each.file().rewritten().stream()))).limit(TESTS)
				.flatMap(each -> each.test().rules().stream())
				.collect(Collectors.toCollection(LinkedHashSet::new));
		String texts = rules.stream().map(requirements::find).filter(each -> each != null)
				.map(each -> each + ": " + each.criterion()).collect(Collectors.joining("\n"));
		String codes = tests.stream().map(each -> Prompts.shorten(each.test().code(), CODE_LIMIT)).collect(Collectors.joining("\n\n"));
		String log = tests.stream().map(BrokenTest::log).filter(each -> !each.isEmpty()).distinct().collect(Collectors.joining("\n\n"));
		boolean isPage = suspects.stream().anyMatch(each -> each.file().type() == Type.E2E)
				|| tests.stream().anyMatch(each -> BrokenFile.typeOf(each.test().file()) == Type.E2E);
		Set<String> areas = rules.stream().map(rule -> rule.replaceAll("^N?FR-|-\\d+$", "")).collect(Collectors.toSet());
		String diff = (isPage ? ids.diff() + "\n" : "") + changes.diffStartingWith(areas);
		return mask.apply(Prompts.brokenTests(broken, codes, texts, log, diff.isBlank() && changes.note() == null && ids.diff().isBlank()
				? "Uygulama kodu değişmedi." : Prompts.shorten(diff, DIFF_LIMIT)));
	}
}
