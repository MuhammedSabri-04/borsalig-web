// P-13.9 – API testinin beklediği değerleri bilerek yanlış yapar (NFR-CI-09), P-13.12 – E2E testininkileri de
package com.muhammedsabri.agent.testwriter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LiteralExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCatalog;

// Her denetim için testin, sadece o denetimin yanlış değer beklediği bir kopyası üretilir. Hepsi tek çalışmada denenir ve hepsi
// kırılmalıdır: kırılmayan kopyanın denetimi hiç çalışmıyor demektir.
// Testin değişmemiş iki tekrarı da aynı sınıftadır: test aynı veritabanında yeniden çalışınca da geçmelidir.
// code: kopyalardan oluşan sınıf. repeats: tekrarların adları. checks: kopyanın adı → değiştirilen denetim. unchecked: hiçbir denetimi olmayan testler.
public record WrongValues(String code, List<String> repeats, Map<String, String> checks, List<String> unchecked) {

	// Sağlam kodda kaç kez geçmeli. İlki testin kendisidir, bu sınıfta kalanlar durur.
	static final int RUNS = 3;

	private static final String WRONG_TEXT = "ajanın bilerek yanlış yazdığı değer";
	// Uygulamanın hiç dönmediği bir durum kodu.
	private static final String WRONG_STATUS = "418";

	private static final Map<String, String> JSON_OPPOSITES = Map.of("exists", "doesNotExist", "doesNotExist", "exists",
			"isEmpty", "isNotEmpty", "isNotEmpty", "isEmpty", "isNumber", "doesNotExist", "isString", "doesNotExist", "isBoolean",
			"doesNotExist", "isArray", "doesNotExist", "isMap", "doesNotExist");
	private static final Map<String, String> ASSERT_OPPOSITES = Map.ofEntries(Map.entry("isEqualTo", "isNotEqualTo"),
			Map.entry("isNotEqualTo", "isEqualTo"), Map.entry("isEqualByComparingTo", "isNotEqualByComparingTo"),
			Map.entry("isTrue", "isFalse"), Map.entry("isFalse", "isTrue"), Map.entry("isNull", "isNotNull"),
			Map.entry("isNotNull", "isNull"), Map.entry("isEmpty", "isNotEmpty"), Map.entry("isNotEmpty", "isEmpty"),
			Map.entry("isZero", "isNotZero"), Map.entry("isNotZero", "isZero"), Map.entry("isPositive", "isNotPositive"),
			Map.entry("isNegative", "isNotNegative"), Map.entry("isNotNegative", "isNegative"),
			Map.entry("isGreaterThan", "isLessThanOrEqualTo"), Map.entry("isLessThanOrEqualTo", "isGreaterThan"),
			Map.entry("isLessThan", "isGreaterThanOrEqualTo"), Map.entry("isGreaterThanOrEqualTo", "isLessThan"),
			Map.entry("doesNotContain", "contains"), Map.entry("startsWith", "doesNotStartWith"),
			Map.entry("endsWith", "doesNotEndWith"));
	private static final Map<String, String> JUNIT_OPPOSITES = Map.of("assertEquals", "assertNotEquals", "assertNotEquals",
			"assertEquals", "assertTrue", "assertFalse", "assertFalse", "assertTrue", "assertNull", "assertNotNull", "assertNotNull",
			"assertNull");
	// Arkasına denetim zinciri yazılamayan metotlar: zincirin ortasındakinin yerine konursa kod derlenmez.
	private static final List<String> LAST_ONLY = List.of("isNull", "isEmpty");

	// code: CodeCheck'ten geçmiş, tek sınıflı bir test dosyası.
	static WrongValues of(String code) {
		CompilationUnit file = JavaSource.parse(code).getResult().orElseThrow();
		ClassOrInterfaceDeclaration type = (ClassOrInterfaceDeclaration) file.getType(0);
		List<String> repeats = new ArrayList<>();
		Map<String, String> checks = new LinkedHashMap<>();
		List<String> unchecked = new ArrayList<>();
		for (MethodDeclaration test : TestCatalog.testMethodsIn(file)) {
			int count = breakersIn(test).size();
			if (count == 0) {
				unchecked.add(test.getNameAsString());
			}
			for (int i = 2; i <= RUNS; i++) {
				String name = test.getNameAsString() + "Tekrar" + i;
				type.addMember(test.clone().setName(name));
				repeats.add(name);
			}
			for (int i = 0; i < count; i++) {
				MethodDeclaration copy = test.clone();
				Breaker breaker = breakersIn(copy).get(i);
				String name = test.getNameAsString() + "Yanlis" + (i + 1);
				checks.put(name, breaker.check());
				breaker.edit().run();
				copy.setName(name);
				type.addMember(copy);
			}
			test.remove();
		}
		return new WrongValues(file.toString(), List.copyOf(repeats), checks, List.copyOf(unchecked));
	}

	// Var olan testlerde her testin son denetimi yerinde yanlış yapılır. Kopyası, aynı veritabanında aynı kayıtları yeniden açmaya
	// çalışıp başka bir nedenle kırılabilirdi.
	public static WrongValues last(String code, Collection<String> methods) {
		CompilationUnit file = JavaSource.parse(code).getResult().orElseThrow();
		Map<String, String> checks = new LinkedHashMap<>();
		List<String> unchecked = new ArrayList<>();
		TestCatalog.testMethodsIn(file).stream().filter(test -> methods.contains(test.getNameAsString())).forEach(test -> {
			List<Breaker> breakers = breakersIn(test);
			if (breakers.isEmpty()) {
				unchecked.add(test.getNameAsString());
			} else {
				checks.put(test.getNameAsString(), breakers.getLast().check());
				breakers.getLast().edit().run();
			}
		});
		return new WrongValues(file.toString(), List.of(), checks, List.copyOf(unchecked));
	}

	// check: denetimin değişmeden önceki yazılışı.
	private record Breaker(String check, Runnable edit) {
	}

	private static List<Breaker> breakersIn(MethodDeclaration test) {
		List<Breaker> breakers = new ArrayList<>();
		for (MethodCallExpr call : test.findAll(MethodCallExpr.class)) {
			Runnable edit = edit(call);
			if (edit != null) {
				breakers.add(new Breaker(call.toString(), edit));
			}
		}
		return breakers;
	}

	// Beklenen değeri yanlış yapan değişiklik, çağrı bir denetim değilse null.
	private static Runnable edit(MethodCallExpr call) {
		String name = call.getNameAsString();
		// jsonPath("$.data", hasSize(2))
		if (isMatcher(call, "jsonPath") && call.getArguments().size() == 2 && !isChained(call)) {
			return () -> call.setArgument(1, new MethodCallExpr("org.hamcrest.Matchers.not", call.getArgument(1).clone()));
		}
		if (JUNIT_OPPOSITES.containsKey(name) && call.getScope().map(scope -> scope.toString().equals("Assertions")).orElse(true)) {
			// Karşıtı import edilmemiş olabilir.
			return () -> call.setName(JUNIT_OPPOSITES.get(name)).setScope(new NameExpr("org.junit.jupiter.api.Assertions"));
		}
		// E2ETest'in beklemeleri: waitForText("order-status", "İptal"), waitForPage("/giris"), tek başına find("login-email").
		if ((name.equals("waitForText") || name.equals("textToBe")) && call.getArguments().size() == 2) {
			return () -> call.setArgument(1, new StringLiteralExpr(WRONG_TEXT));
		}
		if (name.equals("waitForPage") || name.equals("find") && call.getParentNode().orElse(null) instanceof ExpressionStmt) {
			return () -> call.setArguments(NodeList.nodeList(new StringLiteralExpr("/ajanin-yanlis-yazdigi-deger")));
		}
		if (!(call.getScope().orElse(null) instanceof MethodCallExpr scope)) {
			return null;
		}
		if (isMatcher(scope, "status")) {
			return () -> call.setName("is").setArguments(NodeList.nodeList(new IntegerLiteralExpr(WRONG_STATUS)));
		}
		if (isMatcher(scope, "jsonPath") || isMatcher(scope, "content")) {
			return name.equals("value") || name.equals("string")
					? () -> call.setArguments(NodeList.nodeList(new StringLiteralExpr(WRONG_TEXT)))
					: JSON_OPPOSITES.containsKey(name) ? () -> call.setName(JSON_OPPOSITES.get(name)) : null;
		}
		return isAssertThat(scope) ? opposite(call, name) : null;
	}

	private static Runnable opposite(MethodCallExpr call, String name) {
		if (name.equals("hasSize")) {
			return () -> call.setArgument(0, new BinaryExpr(new EnclosedExpr(call.getArgument(0).clone()),
					new IntegerLiteralExpr("1"), BinaryExpr.Operator.PLUS));
		}
		// doesNotContain her türde yok (Optional), isEqualTo var.
		if (name.startsWith("contains")) {
			return () -> call.setName("isEqualTo").setArguments(NodeList.nodeList(new StringLiteralExpr(WRONG_TEXT)));
		}
		String opposite = ASSERT_OPPOSITES.get(name);
		return opposite == null || LAST_ONLY.contains(opposite) && isChained(call) ? null : () -> call.setName(opposite);
	}

	// status() ya da MockMvcResultMatchers.status(). Bir nesnenin status() metodu denetim değildir.
	private static boolean isMatcher(MethodCallExpr call, String name) {
		return call.getNameAsString().equals(name)
				&& call.getScope().map(scope -> scope.toString().equals("MockMvcResultMatchers")).orElse(true);
	}

	// Zincirin başında assertThat(…) var. assertThat(true) uygulamaya bakmaz, denetim sayılmaz.
	private static boolean isAssertThat(MethodCallExpr call) {
		Expression first = call;
		while (first instanceof MethodCallExpr each && each.getScope().orElse(null) instanceof MethodCallExpr scope) {
			first = scope;
		}
		return first instanceof MethodCallExpr each && each.getNameAsString().equals("assertThat") && each.getArguments().size() == 1
				&& !(each.getArgument(0) instanceof LiteralExpr);
	}

	// Sonucuna başka bir metot çağrılıyor.
	private static boolean isChained(MethodCallExpr call) {
		return call.getParentNode().orElse(null) instanceof MethodCallExpr outer
				&& outer.getScope().filter(scope -> scope == call).isPresent();
	}
}
