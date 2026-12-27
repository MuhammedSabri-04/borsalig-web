// P-13.11 – Kırılan testin kendisi bu değişiklikte düzenlenmiş mi
package com.muhammedsabri.agent.repair;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.explore.Git;
import com.muhammedsabri.agent.testwriter.ProjectSources;

public record TestEdits(Path project, String baseSha) {

	private static final Set<String> SETUP = Set.of("BeforeEach", "BeforeAll", "AfterEach", "AfterAll");

	private record Member(String name, BodyDeclaration<?> code) {

		boolean isTest() {
			return code instanceof MethodDeclaration method && TestCatalog.isTest(method);
		}

		boolean isSetup() {
			return SETUP.stream().anyMatch(each -> code.getAnnotationByName(each).isPresent());
		}

		boolean isUsedIn(BodyDeclaration<?> other) {
			return Pattern.compile("\\b" + Pattern.quote(name) + "\\b").matcher(other.toString()).find();
		}

		// Yorum, boşluk ve görünen ad sonucu değiştirmez.
		String meaning() {
			BodyDeclaration<?> copy = code.clone();
			copy.removeComment();
			copy.getAllContainedComments().forEach(Node::remove);
			copy.getAnnotationByName("DisplayName").ifPresent(Node::remove);
			return copy.toString();
		}

	}

	// Testin ve kullandıklarının değişen satırları, git'teki gibi - ve + ile. Değişmediyse ya da eski hâli bilinmiyorsa boş.
	String of(TestCase test) {
		String code = BrokenTestFinder.read(test.file());
		ProjectSources tests = new ProjectSources(project.resolve(BrokenTestFinder.TESTS));
		List<String> files = Stream.concat(Stream.of(project.relativize(test.file()).toString().replace('\\', '/')),
				tests.baseClassesOf(code).stream().map(each -> BrokenTestFinder.TESTS + "/" + each.replace('.', '/') + ".java")).toList();
		Git.Output changed = Git.diff(project, baseSha, 0, files.toArray(String[]::new));
		if (changed.error() != null || changed.text().isEmpty()) {
			return "";
		}
		Map<String, Member> before = new LinkedHashMap<>();
		Map<String, Member> now = new LinkedHashMap<>();
		for (String file : files) {
			// O commit'te olmayan dosyanın metni boştur, içindeki her şey yeni sayılır.
			before.putAll(membersOf(file, Git.show(project, baseSha, file).text()));
			now.putAll(membersOf(file, BrokenTestFinder.read(project.resolve(file))));
		}
		// Silinen bir hazırlık metodu da testi bozabilir. Silinen yardımcı metot ise derlemeyi bozardı.
		Stream<String> removed = before.entrySet().stream().filter(each -> each.getValue().isSetup() && !now.containsKey(each.getKey()))
				.map(Map.Entry::getKey);
		return Stream.concat(removed, usedBy(test, now).stream()).map(key -> {
			Member was = before.get(key);
			Member is = now.get(key);
			return was != null && is != null && was.meaning().equals(is.meaning()) ? "" : diff(linesOf(was), linesOf(is));
		}).collect(Collectors.joining());
	}

	private static List<String> linesOf(Member member) {
		return member == null ? List.of() : member.code().getTokenRange().orElseThrow().toString().lines().map(String::strip)
				.filter(line -> !line.isEmpty()).toList();
	}

	private static Map<String, Member> membersOf(String file, String code) {
		Map<String, Member> members = new LinkedHashMap<>();
		JavaSource.parse(code.replace("\r\n", "\n")).getResult().ifPresent(unit -> {
			unit.findAll(FieldDeclaration.class).forEach(field -> field.getVariables()
					.forEach(each -> members.put(file + " " + each.getNameAsString(), new Member(each.getNameAsString(), field))));
			unit.findAll(MethodDeclaration.class).forEach(method -> members
					.put(file + " " + method.getSignature().asString(), new Member(method.getNameAsString(), method)));
		});
		return members;
	}

	// Testin kendisi, hazırlık metotları ve bunların kullandığı alanlar ile yardımcı metotlar.
	private static List<String> usedBy(TestCase test, Map<String, Member> members) {
		List<String> used = new ArrayList<>();
		members.forEach((key, each) -> {
			if (each.isTest() ? each.name().equals(test.method()) : each.isSetup()) {
				used.add(key);
			}
		});
		for (int i = 0; i < used.size(); i++) {
			BodyDeclaration<?> user = members.get(used.get(i)).code();
			members.forEach((key, each) -> {
				if (!each.isTest() && !used.contains(key) && each.isUsedIn(user)) {
					used.add(key);
				}
			});
		}
		return used;
	}

	private static String diff(List<String> before, List<String> after) {
		// same[i][j]: iki metnin i ve j'den sonraki kısımlarında ortak satır sayısı.
		int[][] same = new int[before.size() + 1][after.size() + 1];
		for (int i = before.size() - 1; i >= 0; i--) {
			for (int j = after.size() - 1; j >= 0; j--) {
				same[i][j] = before.get(i).equals(after.get(j)) ? same[i + 1][j + 1] + 1 : Math.max(same[i + 1][j], same[i][j + 1]);
			}
		}
		StringBuilder lines = new StringBuilder();
		int i = 0;
		int j = 0;
		while (i < before.size() || j < after.size()) {
			if (i < before.size() && j < after.size() && before.get(i).equals(after.get(j))) {
				i++;
				j++;
			} else if (j == after.size() || i < before.size() && same[i + 1][j] >= same[i][j + 1]) {
				lines.append("- ").append(before.get(i++)).append('\n');
			} else {
				lines.append("+ ").append(after.get(j++)).append('\n');
			}
		}
		return lines.toString();
	}
}
