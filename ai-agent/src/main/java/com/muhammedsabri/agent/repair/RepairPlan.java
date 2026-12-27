// P-13.11 – Hangi testin onarılacağı, P-13.12 – adı değişen kimlikler
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.repair.BrokenTest.Kind;
import com.muhammedsabri.agent.repair.BrokenTestFinder.Found;

// jobs: birlikte onarılacak dosyalar. renamed: adı değişen bir data-testid'yi kullanan bütün E2E dosyaları, kırılmayanlar da. Kimlik
// ortak sınıftaysa kırılan testlerin dosyası da buradadır: kendisi değişmez, sınavda çalışır.
// skipped: neden onarılmayacağı baştan belli olanlar.
public record RepairPlan(List<Verdict> verdicts, List<List<BrokenFile>> jobs, List<BrokenFile> renamed, List<Repair> skipped) {

	// Bir kuralın testleri 4 dosyaya yayılabiliyor (unit, API, E2E). Süreyi --max-seconds sınırlar.
	private static final int FILES = 5;

	private static final String SHARED = "support/E2ETest.java";

	public static RepairPlan of(Path project, Found found, RuleChanges changes, TestIdChanges ids) {
		Classifier classifier = new Classifier(changes);
		List<Verdict> verdicts = found.tests().stream().map(each -> new Verdict(each, classifier.stateOf(each))).toList();
		Map<Path, List<Verdict>> byFile = verdicts.stream()
				.collect(Collectors.groupingBy(each -> each.broken().test().file(), LinkedHashMap::new, Collectors.toList()));
		List<BrokenFile> notCompiled = new ArrayList<>();
		List<BrokenFile> failed = new ArrayList<>();
		List<BrokenFile> renamed = verdicts.stream().allMatch(each -> each.broken().oldIds().isEmpty()) ? List.of()
				: usersOf(project, ids, byFile);
		byFile.forEach((file, own) -> {
			// Sadece kimliği değişen testler ayrıca onarılır.
			if (own.stream().anyMatch(each -> each.state().isRepairable() && each.broken().oldIds().isEmpty()
					|| each.state() == State.RULE_CHANGED)) {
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
					: notCompiled.stream().filter(each -> reasonNot(project, each) != null).findFirst()
							.map(each -> each.name() + ": " + reasonNot(project, each)).orElse(null);
			if (reason == null) {
				jobs.add(notCompiled);
			} else {
				notCompiled.forEach(each -> skipped.add(Repair.failed(each, reason)));
			}
		}
		for (BrokenFile each : failed) {
			String reason = jobs.size() == FILES ? "ajan bir çalışmada en fazla " + FILES + " dosya onarır"
					: renamed.stream().anyMatch(file -> file.file().equals(each.file()))
							? "aynı dosyada kimlik de değişti, önce onun onarımı birleştirilmeli" : reasonNot(project, each);
			if (reason == null) {
				jobs.add(List.of(each));
			} else {
				skipped.add(Repair.failed(each, reason));
			}
		}
		return new RepairPlan(verdicts, jobs, renamed, skipped);
	}

	private static List<BrokenFile> usersOf(Path project, TestIdChanges ids, Map<Path, List<Verdict>> byFile) {
		List<BrokenFile> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(project.resolve(BrokenTestFinder.TESTS))) {
			for (Path file : files.filter(each -> each.toString().endsWith(".java")).sorted().toList()) {
				BrokenFile each = BrokenFile.of(project, file, byFile.getOrDefault(file, List.of()), List.of());
				boolean isPage = each.type() == BrokenFile.Type.E2E || file.toString().replace('\\', '/').endsWith(SHARED);
				if (isPage && (!ids.renamedIn(each.code()).isEmpty()
						|| each.outdated().stream().anyMatch(test -> !test.oldIds().isEmpty()))) {
					users.add(each);
				}
			}
		} catch (IOException e) {
			throw new AgentException("Test klasörü okunamadı", e);
		}
		return examined(users, ids);
	}

	// Sınava her dosyadan bir test girer, yer kalırsa kırılanların öbürleri. Kırılanı olmayan dosyada kimliği kullanan ilk test seçilir.
	private static List<BrokenFile> examined(List<BrokenFile> files, TestIdChanges ids) {
		Map<BrokenFile, List<String>> chosen = new LinkedHashMap<>();
		for (BrokenFile file : files) {
			List<String> broken = file.outdated().stream().filter(each -> !each.oldIds().isEmpty()).map(each -> each.test().method()).toList();
			chosen.put(file, new ArrayList<>(!broken.isEmpty() ? broken : testsUsing(ids, file).stream().limit(1).toList()));
		}
		int left = BrokenFile.E2E_LIMIT - (int) chosen.values().stream().filter(each -> !each.isEmpty()).count();
		List<BrokenFile> examined = new ArrayList<>();
		for (Map.Entry<BrokenFile, List<String>> each : chosen.entrySet()) {
			int count = Math.min(each.getValue().size(), 1 + Math.max(0, left));
			left -= Math.max(0, count - 1);
			examined.add(each.getKey().examining(List.copyOf(each.getValue().subList(0, count))));
		}
		return examined;
	}

	// Kimliği kendisi ya da çağırdığı yardımcı metot kullanan testler.
	private static List<String> testsUsing(TestIdChanges ids, BrokenFile file) {
		CompilationUnit unit = JavaSource.parse(file.code()).getResult().orElseThrow();
		List<MethodDeclaration> methods = unit.findAll(MethodDeclaration.class);
		Set<String> users = new HashSet<>();
		int before;
		do {
			before = users.size();
			for (MethodDeclaration method : methods) {
				if (!ids.renamedIn(method.toString()).isEmpty()
						|| method.findAll(MethodCallExpr.class).stream().anyMatch(call -> users.contains(call.getNameAsString()))) {
					users.add(method.getNameAsString());
				}
			}
		} while (users.size() > before);
		return TestCatalog.testsIn(file.file(), unit).stream().map(TestCase::method).filter(users::contains).toList();
	}

	// Onarılabilirse null.
	private static String reasonNot(Path project, BrokenFile file) {
		return switch (file.type()) {
			case OTHER -> "ortak sınıf ya da okunamayan dosya, elle düzeltilmeli";
			case UNIT, API -> null;
			// Sayfasız her E2E testi kırılır, sınav onarımı değil bunu ölçerdi.
			case E2E -> BrokenTestFinder.hasPages(project) ? null : "sayfalar derlenmemiş, E2E testi sınanamaz";
		};
	}

	// Teste dokunulmayan durumlar.
	public List<Verdict> untouched() {
		return verdicts.stream().filter(each -> !each.state().isRepairable()).toList();
	}
}
