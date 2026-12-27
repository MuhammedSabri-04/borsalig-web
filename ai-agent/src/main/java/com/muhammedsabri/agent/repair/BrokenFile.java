// P-13.11 – Onarılacak bir test dosyası, P-13.12 – E2E testleri
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;

// className: paketiyle birlikte. outdated ve rewritten: derlenmeyen ve gereksinimi değişen testler. examined: sınavda çalışacak
// metotlar, kırık kalacağı bilinenler hariç. errors: derleme hataları, yoksa boş.
public record BrokenFile(Path file, String className, Type type, String code, List<BrokenTest> outdated,
		List<BrokenTest> rewritten, List<String> examined, List<CompileError> errors) {

	public enum Type {
		UNIT, API, E2E,
		// Test metodu olmayan ortak sınıf ya da çözülemeyen dosya.
		OTHER
	}

	// Kırık bir E2E testi 10 saniye bekler, sınavda sadece onarılanlardan bu kadarı çalışır.
	static final int E2E_LIMIT = 5;

	public State state() {
		return rewritten.isEmpty() ? State.TEST_OUTDATED : State.RULE_CHANGED;
	}

	public String name() {
		return className.substring(className.lastIndexOf('.') + 1);
	}

	Set<String> rewrittenMethods() {
		return methods(rewritten);
	}

	private static Set<String> methods(Collection<BrokenTest> tests) {
		return tests.stream().map(each -> each.test().method()).collect(Collectors.toSet());
	}

	// verdicts: bu dosyanın bütün kırılan testleri.
	static BrokenFile of(Path project, Path file, List<Verdict> verdicts, List<CompileError> errors) {
		String code = BrokenTestFinder.read(file);
		CompilationUnit unit = JavaSource.parse(code).getResult().orElse(null);
		List<TestCase> tests = unit == null || !JavaSource.parse(code).isSuccessful() ? List.of() : TestCatalog.testsIn(file, unit);
		Set<String> stayBroken = methods(verdicts.stream().filter(each -> !each.state().isRepairable()).map(Verdict::broken).toList());
		Type type = tests.isEmpty() ? Type.OTHER : typeOf(unit);
		Set<String> repaired = methods(verdicts.stream().filter(each -> each.state().isRepairable()).map(Verdict::broken).toList());
		List<String> examined = tests.stream().map(TestCase::method)
				.filter(method -> type == Type.E2E ? repaired.contains(method) : !stayBroken.contains(method)).distinct()
				.limit(type == Type.E2E ? E2E_LIMIT : Long.MAX_VALUE).toList();
		return new BrokenFile(file, BrokenTestFinder.classNameOf(project, file), type, code, with(State.TEST_OUTDATED, verdicts),
				with(State.RULE_CHANGED, verdicts), examined, errors);
	}

	BrokenFile examining(List<String> methods) {
		return new BrokenFile(file, className, type, code, outdated, rewritten, methods, errors);
	}

	static Type typeOf(Path file) {
		return JavaSource.parse(BrokenTestFinder.read(file)).getResult().map(BrokenFile::typeOf).orElse(Type.OTHER);
	}

	private static List<BrokenTest> with(State state, List<Verdict> verdicts) {
		return verdicts.stream().filter(each -> each.state() == state).map(Verdict::broken).toList();
	}

	// Etiket sınıfın kendisinde ya da temel sınıfındadır.
	private static Type typeOf(CompilationUnit unit) {
		String bases = unit.getTypes().stream().filter(ClassOrInterfaceDeclaration.class::isInstance)
				.flatMap(type -> ((ClassOrInterfaceDeclaration) type).getExtendedTypes().stream()).map(each -> each.getNameAsString())
				.collect(Collectors.joining(" "));
		String tags = unit.findAll(SingleMemberAnnotationExpr.class, each -> each.getNameAsString().equals("Tag")).toString();
		return (bases + tags).matches("(?s).*(?:E2ETest|\"e2e\").*") ? Type.E2E
				: (bases + tags).matches("(?s).*(?:IntegrationTest|\"integration\").*") ? Type.API : Type.UNIT;
	}
}
