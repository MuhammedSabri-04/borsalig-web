// P-13.5 – Projedeki testler ve denedikleri gereksinimler, P-13.6 – test metodunun kodu
package com.muhammedsabri.agent.analysis;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.muhammedsabri.agent.AgentException;

// Kod JavaParser ile okunur: düz metin araması yorum satırındaki "@Test"i de test sayardı.
public class TestCatalog {

	private static final Set<String> TEST_ANNOTATIONS = Set.of("Test", "ParameterizedTest", "RepeatedTest");
	private static final Pattern RULE = Pattern.compile("N?FR-[A-Z]+-\\d+|INV-\\d+");

	private final List<TestCase> tests;

	private TestCatalog(List<TestCase> tests) {
		this.tests = List.copyOf(tests);
	}

	public static TestCatalog read(Path testsDir) {
		List<Path> files;
		try (Stream<Path> tree = Files.walk(testsDir)) {
			files = tree.filter(file -> file.toString().endsWith(".java")).sorted().toList();
		} catch (IOException e) {
			throw new AgentException("Test klasörü okunamadı: " + testsDir, e);
		}
		JavaParser parser = new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_21));
		List<TestCase> tests = new ArrayList<>();
		for (Path file : files) {
			CompilationUnit unit = parse(parser, file);
			for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
				if (method.getAnnotations().stream().anyMatch(each -> TEST_ANNOTATIONS.contains(each.getNameAsString()))) {
					tests.add(testCase(file, method));
				}
			}
		}
		return new TestCatalog(tests);
	}

	private static CompilationUnit parse(JavaParser parser, Path file) {
		try {
			ParseResult<CompilationUnit> result = parser.parse(file);
			return result.getResult().filter(unit -> result.isSuccessful())
					.orElseThrow(() -> new AgentException("Test dosyası okunamadı: " + file + " " + result.getProblems()));
		} catch (IOException e) {
			throw new AgentException("Test dosyası okunamadı: " + file, e);
		}
	}

	private static TestCase testCase(Path file, MethodDeclaration method) {
		// "a" + "b" biçiminde bölünmüş adlar da birleşsin.
		StringBuilder displayName = new StringBuilder();
		method.getAnnotationByName("DisplayName").ifPresent(
				annotation -> annotation.findAll(StringLiteralExpr.class).forEach(text -> displayName.append(text.asString())));
		Set<String> rules = new LinkedHashSet<>();
		Matcher matcher = RULE.matcher(displayName);
		while (matcher.find()) {
			rules.add(matcher.group());
		}
		String className = method.findAncestor(TypeDeclaration.class).map(type -> type.getNameAsString()).orElse("");
		return new TestCase(file, className, method.getNameAsString(), displayName.toString(), rules, method.toString());
	}

	public List<TestCase> tests() {
		return tests;
	}

	// Adında bu numara geçen testler.
	public List<TestCase> of(String rule) {
		return tests.stream().filter(test -> test.rules().contains(rule)).toList();
	}

	public int count(String rule) {
		return of(rule).size();
	}
}
