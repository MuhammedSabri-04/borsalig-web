// P-13.11 – Onarımın beklenen sonucu değiştirmediğini denetler (K17, NFR-CI-10)
package com.muhammedsabri.agent.repair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.LiteralExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.MethodReferenceExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.metamodel.PropertyMetaModel;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;

// İki dosya ağaç olarak karşılaştırılır: metin karşılaştırması satır bölünmesini değişiklik sayar, gizlenmiş bir değeri görmezdi.
// broken: derleyicinin hata verdiği adlar, sadece bunlar değişebilir. rewritten: gereksinimi değiştiği için beklentisi serbest testler.
public class ExpectationGuard {

	private final Set<String> broken;
	private final Set<String> rewritten;
	private final List<String> problems = new ArrayList<>();

	private ExpectationGuard(Set<String> broken, Set<String> rewritten) {
		this.broken = broken;
		this.rewritten = rewritten;
	}

	// Boşsa öneri kabul edilebilir, değilse LLM'e geri verilecek cümleler. before: çözülebilen bir Java dosyası.
	public static List<String> check(String before, String after, Set<String> broken, Set<String> rewritten) {
		var parsed = JavaSource.parse(after);
		if (!parsed.isSuccessful()) {
			return List.of("Java kodu okunamadı: " + parsed.getProblems().getFirst().getVerboseMessage());
		}
		ExpectationGuard guard = new ExpectationGuard(broken, rewritten);
		guard.compare(JavaSource.parse(before).getResult().orElseThrow(), parsed.getResult().orElseThrow());
		return guard.problems.stream().distinct().toList();
	}

	private void compare(CompilationUnit before, CompilationUnit after) {
		if (before.getTypes().size() != 1 || after.getTypes().size() != 1
				|| !(before.getType(0) instanceof ClassOrInterfaceDeclaration old)
				|| !(after.getType(0) instanceof ClassOrInterfaceDeclaration now)
				|| !before.getPackageDeclaration().equals(after.getPackageDeclaration())
				|| !old.getName().equals(now.getName()) || !allSame(old.getExtendedTypes(), now.getExtendedTypes())
				|| !allSame(old.getImplementedTypes(), now.getImplementedTypes())) {
			problems.add("Sınıfın adı, paketi ve temel sınıfı değiştirilemez");
			return;
		}
		if (!allSame(old.getAnnotations(), now.getAnnotations())) {
			problems.add("Sınıfın anotasyonları değiştirilemez");
		}
		compareImports(before, after);
		compareNames(before, after);
		compareFields(old, now);
		Map<String, CallableDeclaration<?>> left = methodsOf(now);
		methodsOf(old).forEach((name, method) -> {
			CallableDeclaration<?> own = left.remove(name);
			if (own == null) {
				problems.add("Metot silinemez veya adı değiştirilemez: " + method.getNameAsString());
			} else if (rewritten.contains(method.getNameAsString()) && isTest(method)) {
				compareRewritten(method, own);
			} else {
				compareMethod(method, own);
			}
		});
		left.values().stream().filter(method -> isTest(method) || isCheck(method.getNameAsString()))
				.forEach(method -> problems.add("Yeni test ya da denetim metodu eklenemez: " + method.getNameAsString()));
		if (otherMembers(old) != otherMembers(now)) {
			problems.add("Sınıfın içine yeni sınıf ya da başlatma bloğu eklenemez, olan silinemez");
		}
	}

	// assertThat başka bir sınıftan gelseydi beklentilerin yazısı aynı kalır, anlamı değişirdi.
	private void compareImports(CompilationUnit before, CompilationUnit after) {
		before.getImports().stream().filter(each -> !each.getNameAsString().startsWith("com.muhammedsabri."))
				.filter(each -> after.getImports().stream().noneMatch(own -> same(each, own)))
				.forEach(each -> problems.add("Kütüphane import'u silinemez: " + each.getNameAsString()));
	}

	// Temel sınıftan gelen BAKIYE sabiti testte yeniden tanımlansaydı beklenen değer görünmeden değişirdi.
	private void compareNames(CompilationUnit before, CompilationUnit after) {
		Set<String> used = before.findAll(NameExpr.class).stream().map(NameExpr::getNameAsString).collect(Collectors.toSet());
		used.removeAll(declaredIn(before));
		used.retainAll(declaredIn(after));
		used.stream().sorted().forEach(name -> problems.add("Var olan ad yeniden tanımlanamaz: " + name));
	}

	private static Set<String> declaredIn(CompilationUnit file) {
		Set<String> names = new TreeSet<>();
		file.findAll(VariableDeclarator.class).forEach(each -> names.add(each.getNameAsString()));
		file.findAll(Parameter.class).forEach(each -> names.add(each.getNameAsString()));
		return names;
	}

	// Beklenen değer çoğu zaman bir sabitte durur, ilk değeri değişirse beklenti de değişir.
	private void compareFields(ClassOrInterfaceDeclaration old, ClassOrInterfaceDeclaration now) {
		for (FieldDeclaration field : old.getFields()) {
			field.getVariables().forEach(variable -> {
				boolean isKept = now.getFieldByName(variable.getNameAsString()).filter(own -> allSame(field.getAnnotations(),
						own.getAnnotations()) && own.getVariables().stream().anyMatch(each -> same(variable, each))).isPresent();
				if (!isKept) {
					problems.add("Alan değiştirilemez: " + variable + hint());
				}
			});
		}
	}

	// Ortak değeri, gereksinimi değişmeyen testler de kullanıyor olabilir.
	private String hint() {
		return rewritten.isEmpty() ? "" : ". Ona dokunma, yeni değeri şu testlerin içinde denetle: " + String.join(", ", new TreeSet<>(rewritten));
	}

	private void compareMethod(CallableDeclaration<?> old, CallableDeclaration<?> now) {
		String name = old.getNameAsString();
		if (!allSame(old.getAnnotations(), now.getAnnotations())) {
			problems.add(name + ": anotasyonlar (@DisplayName, @CsvSource, @Disabled…) değiştirilemez");
		}
		if (!allSame(old.getParameters(), now.getParameters())) {
			problems.add(name + ": metodun parametreleri değiştirilemez");
		}
		List<Expression> kept = expectationsIn(now);
		int next = 0;
		for (Expression expectation : expectationsIn(old)) {
			while (next < kept.size() && !same(expectation, kept.get(next))) {
				next++;
			}
			if (next == kept.size()) {
				problems.add(name + ": beklenti silindi, yeri ya da içeriği değişti: " + expectation + (isTest(old) ? "" : hint()));
				break;
			}
			next++;
		}
		compareLocals(old, now);
		if (!flowOf(old).equals(flowOf(now))) {
			problems.add(name + ": if, döngü, try, return, throw, lambda, atama veya ?: eklenemez, silinemez");
		}
		if (!keeps(valuesIn(old), valuesIn(now), String::equals)) {
			problems.add(name + ": eski sayı, metin ve sabitler sırasıyla durmalı: " + String.join(", ", valuesIn(old)));
		}
	}

	// "expected = fiyat.multiply(adet)" gibi, beklentide kullanılan yerel değişkenler.
	private void compareLocals(CallableDeclaration<?> old, CallableDeclaration<?> now) {
		Set<String> used = expectationsIn(old).stream().flatMap(each -> each.findAll(NameExpr.class).stream())
				.map(NameExpr::getNameAsString).collect(Collectors.toSet());
		List<VariableDeclarator> own = now.findAll(VariableDeclarator.class);
		old.findAll(VariableDeclarator.class).stream().filter(each -> used.contains(each.getNameAsString()))
				.filter(each -> own.stream().noneMatch(variable -> same(each, variable)))
				.forEach(each -> problems.add(old.getNameAsString() + ": beklentide kullanılan değişken değiştirilemez: " + each));
	}

	private void compareRewritten(CallableDeclaration<?> old, CallableDeclaration<?> now) {
		String name = old.getNameAsString();
		if (!namesOf(old.getAnnotations()).equals(namesOf(now.getAnnotations()))) {
			problems.add(name + ": anotasyon eklenemez, silinemez");
		}
		if (!rulesOf(old).equals(rulesOf(now))) {
			problems.add(name + ": @DisplayName'deki gereksinim numaraları kalmalı: " + String.join(", ", rulesOf(old)));
		}
		if (expectationsIn(now).isEmpty()) {
			problems.add(name + ": testin en az bir beklentisi olmalı");
		}
	}

	// Aynı adlı metotlar sıra numarasıyla ayrılır.
	private static Map<String, CallableDeclaration<?>> methodsOf(ClassOrInterfaceDeclaration type) {
		Map<String, Integer> counts = new HashMap<>();
		Map<String, CallableDeclaration<?>> methods = new LinkedHashMap<>();
		for (BodyDeclaration<?> member : type.getMembers()) {
			if (member instanceof CallableDeclaration<?> method) {
				methods.put(method.getNameAsString() + " " + counts.merge(method.getNameAsString(), 1, Integer::sum), method);
			}
		}
		return methods;
	}

	private static long otherMembers(ClassOrInterfaceDeclaration type) {
		return type.getMembers().stream().filter(member -> member.isTypeDeclaration() || member instanceof InitializerDeclaration)
				.count();
	}

	private static boolean isTest(CallableDeclaration<?> method) {
		return method instanceof MethodDeclaration each && TestCatalog.isTest(each);
	}

	private static Set<String> rulesOf(CallableDeclaration<?> method) {
		return new TreeSet<>(TestCatalog.testCase(null, (MethodDeclaration) method).rules());
	}

	private static Set<String> namesOf(List<AnnotationExpr> annotations) {
		return annotations.stream().map(AnnotationExpr::getNameAsString).collect(Collectors.toCollection(TreeSet::new));
	}

	// Beklentinin en dıştaki ifadesi: mockMvc.perform(…).andExpect(…) zincirinin tamamı, assertThatThrownBy(() -> …) çağrısının tamamı.
	private static List<Expression> expectationsIn(CallableDeclaration<?> method) {
		List<Expression> expectations = new ArrayList<>();
		for (MethodCallExpr call : method.findAll(MethodCallExpr.class, ExpectationGuard::isCheck)) {
			Node outermost = call;
			for (Node node = call; node != method; node = node.getParentNode().orElseThrow()) {
				if (node instanceof Expression) {
					outermost = node;
				}
			}
			Node found = outermost;
			if (expectations.stream().noneMatch(each -> each == found)) {
				expectations.add((Expression) found);
			}
		}
		return expectations;
	}

	// Testin ve ortak sınıfların kendi yardımcıları da assert ile başlar (assertRejected, assertHolding).
	private static boolean isCheck(MethodCallExpr call) {
		return isCheck(call.getNameAsString());
	}

	private static boolean isCheck(String name) {
		return name.startsWith("assert") || name.startsWith("verify") || name.startsWith("andExpect") || name.equals("until")
				|| name.equals("fail") || name.startsWith("waitFor");
	}

	// Testin akışını değiştiren yapılar, sırasıyla. "if (false)" içine alınan bir beklenti yerinde durur ama hiç çalışmazdı.
	private static List<String> flowOf(CallableDeclaration<?> method) {
		return method.findAll(Node.class, node -> node instanceof LambdaExpr || node instanceof ConditionalExpr || node instanceof SwitchExpr
				|| node instanceof AssignExpr || node instanceof Statement && !(node instanceof ExpressionStmt) && !(node instanceof BlockStmt)
						&& !(node instanceof ExplicitConstructorInvocationStmt))
				.stream().map(node -> node.getClass().getSimpleName()).toList();
	}

	// Metodun gövdesindeki sayı, metin ve sabitler. Hata veren çağrının parametreleri sayılmaz, orası değişmek zorundadır.
	private List<String> valuesIn(CallableDeclaration<?> method) {
		return method.findAll(Expression.class, ExpectationGuard::isValue).stream()
				.filter(value -> !isInside(value, method, node -> isBrokenCall(node) || node instanceof AnnotationExpr))
				.map(value -> value.getParentNode().filter(parent -> parent instanceof UnaryExpr).orElse(value).toString()).toList();
	}

	private static boolean isValue(Expression expression) {
		return expression instanceof LiteralExpr
				|| expression.isNameExpr() && isConstant(expression.asNameExpr().getNameAsString())
				|| expression.isFieldAccessExpr() && isConstant(expression.asFieldAccessExpr().getNameAsString());
	}

	private static boolean isConstant(String name) {
		return name.matches("[A-Z][A-Z0-9_]*");
	}

	private static boolean isInside(Node node, Node end, Predicate<Node> kind) {
		for (Node each = node; each != end; each = each.getParentNode().orElseThrow()) {
			if (kind.test(each)) {
				return true;
			}
		}
		return false;
	}

	private boolean isBrokenCall(Node node) {
		return node instanceof MethodCallExpr call && broken.contains(call.getNameAsString()) && !isPartOfCheck(call)
				|| node instanceof ObjectCreationExpr created && broken.contains(created.getType().getNameAsString());
	}

	// assertThat(…).isEqualTo(…), status().isOk(), jsonPath(…).value(…): zincirin başı bir denetimse adı hiçbir durumda değişemez,
	// isEqualTo isNotEqualTo olabilirdi. verify(mock).save(…) hariç: save uygulamanın metodudur.
	private static boolean isPartOfCheck(MethodCallExpr call) {
		if (isCheck(call)) {
			return true;
		}
		Expression first = call.getScope().orElse(null);
		if (first instanceof MethodCallExpr each && each.getNameAsString().startsWith("verify")) {
			return false;
		}
		while (first instanceof MethodCallExpr each) {
			if (each.getScope().isEmpty()) {
				return isCheck(each) || each.getNameAsString().matches("status|jsonPath|content|header|cookie");
			}
			first = each.getScope().get();
		}
		return false;
	}

	// old'un her elemanı now'da aynı sırayla var, araya yenisi girebilir.
	private static <T> boolean keeps(List<? extends T> old, List<? extends T> now, BiPredicate<T, T> same) {
		int next = 0;
		for (T each : now) {
			if (next < old.size() && same.test(old.get(next), each)) {
				next++;
			}
		}
		return next == old.size();
	}

	private boolean allSame(List<? extends Node> old, List<? extends Node> now) {
		if (old.size() != now.size()) {
			return false;
		}
		for (int i = 0; i < old.size(); i++) {
			if (!same(old.get(i), now.get(i))) {
				return false;
			}
		}
		return true;
	}

	// Yorumlar ve boşluklar dışında aynı mı? Hata veren ad değişmiş ve o çağrıya parametre eklenmiş olabilir.
	private boolean same(Node old, Node now) {
		if (old instanceof SimpleName was && now instanceof SimpleName is) {
			return was.getIdentifier().equals(is.getIdentifier()) || broken.contains(was.getIdentifier())
					&& !(was.getParentNode().orElse(null) instanceof MethodCallExpr call && isPartOfCheck(call));
		}
		if (old.getClass() != now.getClass()) {
			return false;
		}
		boolean canGrow = isBrokenCall(old);
		for (PropertyMetaModel property : old.getMetaModel().getAllPropertyMetaModels()) {
			if (property.getName().equals("comment")) {
				continue;
			}
			Object was = property.getValue(old);
			Object is = property.getValue(now);
			if (was == null || is == null) {
				if (was != is) {
					return false;
				}
			} else if (property.isNodeList()) {
				List<Node> wasAll = nodes(was);
				List<Node> isAll = nodes(is);
				if (!(canGrow && property.getName().equals("arguments") ? keeps(wasAll, isAll, this::same) : allSame(wasAll, isAll))) {
					return false;
				}
			} else if (property.isNode()) {
				if (!same((Node) was, (Node) is)) {
					return false;
				}
			} else if (!was.equals(is) && !(old instanceof MethodReferenceExpr && broken.contains(was.toString()))) {
				return false;
			}
		}
		return true;
	}

	private static List<Node> nodes(Object list) {
		return ((List<?>) list).stream().map(Node.class::cast).toList();
	}
}
