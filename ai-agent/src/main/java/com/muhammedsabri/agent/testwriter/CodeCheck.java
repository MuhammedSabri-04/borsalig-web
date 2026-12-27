// P-13.9 – Sınavın ilk sorusu: LLM'in yazdığı kod çalıştırılabilir mi?
package com.muhammedsabri.agent.testwriter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.MethodReferenceExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.explore.Requirements;

// Kod, çalıştırılmadan önce okunur. LLM anahtarları ajanın sürecinde durur ve aynı makinede çalışan bir test dosya okuyarak
// ya da süreç başlatarak onlara ulaşabilirdi. Bu yüzden yasaklar değil izinler sayılır, listede olmayan paket reddedilir.
// className: okunamadıysa null. problems: LLM'e geri verilecek cümleler, boşsa kod çalıştırılabilir.
public record CodeCheck(String className, List<String> problems) {

	static final String PACKAGE = "com.muhammedsabri.ai";

	private static final String PROJECT = "com.muhammedsabri.";
	private static final Set<String> PACKAGES = Set.of("org.junit.jupiter.api", "org.junit.jupiter.api.extension",
			"org.junit.jupiter.params", "org.junit.jupiter.params.provider", "org.mockito", "org.mockito.junit.jupiter",
			"org.assertj.core.api", "org.springframework.dao", "org.springframework.data.domain", "org.springframework.orm",
			"org.springframework.security.access", "org.springframework.security.authentication",
			"org.springframework.security.crypto.password", "java.util", "java.util.function", "java.util.stream", "java.math",
			"java.time", "java.time.temporal");
	// Sadece API testinde: istek gönderen ve cevabı okuyan sınıflar.
	private static final Set<String> API_PACKAGES = Set.of("org.springframework.test.web.servlet",
			"org.springframework.test.web.servlet.request", "org.springframework.test.web.servlet.result",
			"org.springframework.http", "org.hamcrest", "org.hamcrest.text", "com.jayway.jsonpath", "java.nio.charset");
	// Veritabanını (Testcontainers), test profilini ve etiketi bunlar belirler. Başka türlü kurulan bir test başka bir
	// veritabanına bağlanabilirdi (kesin kural 1).
	private static final Set<String> API_BASES = Set.of("TradingIntegrationTest", "AuthIntegrationTest");
	private static final String SUPPORT = "com.muhammedsabri.support.";
	private static final String STARTER = "com.muhammedsabri.starter.";
	// java.lang import istemez, bu yüzden adıyla yasaklanır. Kalanlar izinli paketlerde durup dosya okuyabilen, iş parçacığı
	// başlatabilen veya sınıf yükleyebilenlerdir.
	private static final Set<String> TYPES = Set.of("System", "Runtime", "Process", "ProcessBuilder", "ProcessHandle", "Thread",
			"ThreadGroup", "Class", "ClassLoader", "ClassValue", "Module", "ModuleLayer", "StackWalker", "Scanner", "Formatter",
			"ServiceLoader", "Timer", "TimerTask", "ResourceBundle", "PropertyResourceBundle", "CsvFileSource");
	// Bir nesnenin sınıfından ya da uygulamanın context'inden yola çıkıp yasaklı sınıflara, dosyalara ve ortama ulaşan metotlar.
	private static final Set<String> REFLECTION = Set.of("getClass", "getClassLoader", "forName", "getMethod", "getMethods",
			"getDeclaredMethod", "getDeclaredMethods", "getDeclaredField", "getDeclaredFields", "getConstructor",
			"getConstructors", "getDeclaredConstructor", "getDeclaredConstructors", "newInstance", "getResource",
			"getResourceAsStream", "getProtectionDomain", "getModule", "getResources", "getBean", "getBeanProvider",
			"getServletContext", "getDispatcherServlet", "getWebApplicationContext", "getApplicationContext", "getEnvironment",
			"getDataSource");

	public static CodeCheck of(String code, Requirements requirements, Gap gap) {
		// Derleyici \u0053ystem yazısını System diye okur, aşağıdaki denetim ise olduğu gibi görürdü.
		if (code.contains("\\u")) {
			return new CodeCheck(null, List.of("\\u ile yazılan karakter kullanılamaz, karakterin kendisini yaz"));
		}
		ParseResult<CompilationUnit> parsed = JavaSource.parse(code);
		if (!parsed.isSuccessful()) {
			return new CodeCheck(null, List.of("Java kodu okunamadı: " + parsed.getProblems().getFirst().getVerboseMessage()));
		}
		CompilationUnit file = parsed.getResult().orElseThrow();
		List<String> problems = new ArrayList<>();
		String className = checkShape(file, problems);
		boolean isApi = gap instanceof RuleGap;
		if (className != null) {
			checkBase(file, (ClassOrInterfaceDeclaration) file.getType(0), isApi, problems);
		}
		file.getImports().forEach(each -> checkImport(each, isApi, problems));
		checkNames(file, problems);
		List<TestCase> tests = TestCatalog.testsIn(Path.of(""), file);
		checkTests(tests, requirements, problems);
		if (gap instanceof RuleGap rule && tests.stream().noneMatch(test -> test.rules().contains(rule.requirement()))) {
			problems.add("En az bir testin @DisplayName'i " + rule.requirement() + " ile başlamalı");
		}
		// JUnit private testi hata vermeden atlar: test geçmiş görünür ama hiç çalışmaz.
		file.findAll(MethodDeclaration.class, method -> method.isPrivate() || method.isStatic()).stream()
				.map(method -> method.getNameAsString()).filter(name -> tests.stream().anyMatch(test -> test.method().equals(name)))
				.forEach(name -> problems.add("Test metodu private veya static olamaz: " + name));
		return new CodeCheck(className, problems.stream().distinct().toList());
	}

	// Var olan bir testin onarımı: dosyada eskiden de bulunan kullanım serbesttir, sadece eklenen denetlenir.
	// before ve after: çözülebilen Java kodu.
	public static List<String> added(String before, String after) {
		if (after.split("\\\\u", -1).length > before.split("\\\\u", -1).length) {
			return List.of("\\u ile yazılan karakter kullanılamaz, karakterin kendisini yaz");
		}
		List<String> problems = usageProblems(after);
		usageProblems(before).forEach(problems::remove);
		return problems.stream().distinct().toList();
	}

	private static List<String> usageProblems(String code) {
		CompilationUnit file = JavaSource.parse(code).getResult().orElseThrow();
		List<String> problems = new ArrayList<>();
		file.getImports().forEach(each -> checkImport(each, true, problems));
		checkNames(file, problems);
		return problems;
	}

	// Ad ASCII olmalıdır: dosya adına ve Maven'ın komut satırına girer.
	private static String checkShape(CompilationUnit file, List<String> problems) {
		if (!file.getPackageDeclaration().map(each -> each.getNameAsString()).orElse("").equals(PACKAGE)) {
			problems.add("Paket " + PACKAGE + " olmalı");
		}
		if (file.getTypes().size() != 1 || !(file.getType(0) instanceof ClassOrInterfaceDeclaration type) || type.isInterface()
				|| !type.getNameAsString().matches("[A-Z][A-Za-z0-9]*Test")) {
			problems.add("Dosyada adı Test ile biten tek bir sınıf olmalı");
			return null;
		}
		return type.getNameAsString();
	}

	private static void checkBase(CompilationUnit file, ClassOrInterfaceDeclaration type, boolean isApi, List<String> problems) {
		if (!isApi) {
			if (!type.getExtendedTypes().isEmpty()) {
				problems.add("Unit testi başka bir sınıftan türeyemez");
			}
			return;
		}
		boolean hasBase = type.getExtendedTypes().stream().map(ClassOrInterfaceType::getNameWithScope)
				.anyMatch(name -> API_BASES.contains(name)
						&& file.getImports().stream().anyMatch(each -> each.getNameAsString().equals(SUPPORT + name)));
		if (!hasBase) {
			problems.add("API testi com.muhammedsabri.support.TradingIntegrationTest'ten türemeli");
		}
		if (!type.getAnnotations().isEmpty()) {
			problems.add("API testinin sınıfına anotasyon yazılamaz, hepsi temel sınıftadır");
		}
	}

	private static void checkImport(ImportDeclaration each, boolean isApi, List<String> problems) {
		String name = each.getNameAsString();
		if (each.isAsterisk() && !each.isStatic()) {
			problems.add("Toplu import kullanılamaz: " + name + ".*");
		} else if (name.startsWith(STARTER) || !(name + ".").startsWith(PROJECT) && !PACKAGES.contains(packageOf(name))
				&& !(isApi && API_PACKAGES.contains(packageOf(name)))) {
			problems.add("Bu import'a izin yok: " + name);
		}
		for (String part : name.split("\\.")) {
			checkType(part, problems);
		}
	}

	private static String packageOf(String className) {
		StringBuilder name = new StringBuilder();
		for (String part : className.split("\\.")) {
			if (Character.isUpperCase(part.charAt(0))) {
				break;
			}
			name.append(name.isEmpty() ? "" : ".").append(part);
		}
		return name.toString();
	}

	private static void checkNames(CompilationUnit file, List<String> problems) {
		file.findAll(SimpleName.class).forEach(name -> checkType(name.getIdentifier(), problems));
		file.findAll(MethodCallExpr.class).forEach(call -> checkMethod(call.getNameAsString(), problems));
		file.findAll(MethodReferenceExpr.class).forEach(reference -> checkMethod(reference.getIdentifier(), problems));
		// Import'suz, tam adıyla yazılan sınıflar: new java.io.File(…), java.nio.file.Files.readString(…)
		file.findAll(ClassOrInterfaceType.class).stream().filter(type -> type.getScope().isPresent() && isPackage(root(type)))
				.filter(type -> !isScope(type))
				.forEach(type -> problems.add("Sınıf tam adıyla yazılamaz, import et: " + type.getNameWithScope()));
		file.findAll(FieldAccessExpr.class).stream()
				.filter(field -> !isPackage(field.getNameAsString()) && isPackageName(field.getScope()))
				.forEach(field -> problems.add("Sınıf tam adıyla yazılamaz, import et: " + field));
		file.findAll(AnnotationExpr.class).forEach(annotation -> checkAnnotation(annotation, problems));
	}

	// "java.io", "java.io.File" yazımının sadece parçasıdır, ayrıca bildirilmez. List<java.io.File> içindeki File parça değildir.
	private static boolean isScope(ClassOrInterfaceType type) {
		return type.getParentNode().orElse(null) instanceof ClassOrInterfaceType outer
				&& outer.getScope().filter(scope -> scope == type).isPresent();
	}

	private static void checkAnnotation(AnnotationExpr annotation, List<String> problems) {
		String name = annotation.getNameAsString();
		if (name.contains(".")) {
			problems.add("Anotasyon tam adıyla yazılamaz, import et: " + name);
		}
		checkType(name, problems);
		if (name.equals("Tag")) {
			problems.add("@Tag kullanılamaz: unit testi etiketsizdir, API testinin etiketi temel sınıfındadır");
		}
		// "java.lang.System#getenv" gibi bir metin, adı kodda geçmeyen bir sınıfın metodunu çağırır.
		if (name.endsWith("Source") && !name.equals("CsvSource") && !name.equals("ValueSource")
				&& annotation.toString().contains("#")) {
			problems.add("@" + name + " sadece bu sınıftaki bir metodu gösterebilir");
		}
	}

	private static void checkType(String name, List<String> problems) {
		if (TYPES.contains(name)) {
			problems.add(name + " kullanılamaz");
		}
	}

	private static void checkMethod(String name, List<String> problems) {
		if (REFLECTION.contains(name)) {
			problems.add(name + "() kullanılamaz");
		}
	}

	private static String root(ClassOrInterfaceType type) {
		return type.getScope().map(CodeCheck::root).orElse(type.getNameAsString());
	}

	// Java'da paket adı küçük, sınıf adı büyük harfle başlar.
	private static boolean isPackage(String name) {
		return Character.isLowerCase(name.charAt(0));
	}

	private static boolean isPackageName(Expression scope) {
		return scope instanceof NameExpr name && isPackage(name.getNameAsString())
				|| scope instanceof FieldAccessExpr field && isPackage(field.getNameAsString()) && isPackageName(field.getScope());
	}

	private static void checkTests(List<TestCase> tests, Requirements requirements, List<String> problems) {
		if (tests.isEmpty()) {
			problems.add("Sınıfta test metodu yok");
		}
		for (TestCase test : tests) {
			if (test.rules().isEmpty()) {
				problems.add(test.method() + " testinin @DisplayName'inde gereksinim numarası yok");
			}
			test.rules().stream().filter(rule -> requirements.find(rule) == null)
					.forEach(rule -> problems.add("Böyle bir gereksinim yok: " + rule));
		}
	}
}
