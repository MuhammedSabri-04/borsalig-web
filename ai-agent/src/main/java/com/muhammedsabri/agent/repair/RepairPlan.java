// P-13.11 – Hangi testin onarılacağı
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.muhammedsabri.agent.repair.BrokenTest.Kind;
import com.muhammedsabri.agent.repair.BrokenTestFinder.Found;

// jobs: birlikte onarılacak dosyalar. skipped: neden onarılmayacağı baştan belli olanlar.
public record RepairPlan(List<Verdict> verdicts, List<List<BrokenFile>> jobs, List<Repair> skipped) {

	private static final int FILES = 3;

	public static RepairPlan of(Path project, Found found, RuleChanges changes) {
		Classifier classifier = new Classifier(changes);
		List<Verdict> verdicts = found.tests().stream().map(each -> new Verdict(each, classifier.stateOf(each))).toList();
		Map<Path, List<Verdict>> byFile = verdicts.stream()
				.collect(Collectors.groupingBy(each -> each.broken().test().file(), LinkedHashMap::new, Collectors.toList()));
		List<BrokenFile> notCompiled = new ArrayList<>();
		List<BrokenFile> failed = new ArrayList<>();
		byFile.forEach((file, own) -> {
			if (own.stream().anyMatch(each -> each.state().isRepairable())) {
				boolean isCompiled = own.getFirst().broken().kind() == Kind.FAILED;
				(isCompiled ? failed : notCompiled).add(BrokenFile.of(project, file, own, found.errorsOf(project, file)));
			}
		});
		List<List<BrokenFile>> jobs = new ArrayList<>();
		List<Repair> skipped = new ArrayList<>();
		// Derlenmeyen dosyaların biri bile kalsa proje derlenmez, öbürlerinin onarımı sınanamaz.
		if (!notCompiled.isEmpty()) {
			String reason = notCompiled.size() > FILES
					? notCompiled.size() + " dosya derlenmiyor, ajan en fazla " + FILES + " dosya onarır"
					: notCompiled.stream().filter(each -> reasonNot(each) != null).findFirst()
							.map(each -> each.name() + ": " + reasonNot(each)).orElse(null);
			if (reason == null) {
				jobs.add(notCompiled);
			} else {
				notCompiled.forEach(each -> skipped.add(Repair.failed(each, reason)));
			}
		}
		for (BrokenFile each : failed) {
			String reason = jobs.size() == FILES ? "ajan bir çalışmada en fazla " + FILES + " dosya onarır" : reasonNot(each);
			if (reason == null) {
				jobs.add(List.of(each));
			} else {
				skipped.add(Repair.failed(each, reason));
			}
		}
		return new RepairPlan(verdicts, jobs, skipped);
	}

	// Onarılabilirse null.
	private static String reasonNot(BrokenFile file) {
		return switch (file.type()) {
			case OTHER -> "ortak sınıf ya da okunamayan dosya, elle düzeltilmeli";
			case E2E -> "E2E testi bu komutla onarılmaz";
			case UNIT, API -> null;
		};
	}

	// Teste dokunulmayan durumlar.
	public List<Verdict> untouched() {
		return verdicts.stream().filter(each -> !each.state().isRepairable()).toList();
	}
}
