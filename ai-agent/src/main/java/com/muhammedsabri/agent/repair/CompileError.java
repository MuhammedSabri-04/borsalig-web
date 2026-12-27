// P-13.11 – Maven çıktısındaki bir derleme hatası
package com.muhammedsabri.agent.repair;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// file: projeye göre yol, "src/test/java/…". message: ayrıntı satırlarıyla (aranan ad, sınıfı).
public record CompileError(String file, int line, String message) {

	private static final String MAIN = "src/main/java/";
	private static final Pattern START = Pattern.compile("\\[ERROR] .*?(src/(?:main|test)/java/.*\\.java):\\[(\\d+),\\d+] (.*)");
	// Derleyicinin bulamadığı ya da parametrelerini uyduramadığı ad. Bulunamayan sabit (DOLDU) sayılmaz, yerine başka bir sabit
	// konsaydı beklenen değer değişirdi. "variable" bulunamayan bir sınıfın adı da olabilir.
	private static final Pattern NAME = Pattern.compile("symbol:\\s+(?:static )?(?:(?:method|class) (\\w+)|variable ([A-Z]\\w*[a-z]\\w*))"
			+ "|(?:method|constructor) (\\w+) in (?:class|interface|record|enum) "
			+ "|no suitable (?:method|constructor) found for (\\w+)\\(");
	private static final Pattern TYPE = Pattern.compile("com\\.muhammedsabri(?:\\.[a-z]\\w*)*\\.[A-Z]\\w*");

	// Maven hataları iki kez yazar, ilk liste yeter.
	static List<CompileError> in(String output) {
		List<CompileError> errors = new ArrayList<>();
		for (String line : output.lines().dropWhile(each -> !each.contains("COMPILATION ERROR")).skip(1)
				.takeWhile(each -> !each.contains("BUILD FAILURE")).toList()) {
			Matcher start = START.matcher(line.replace('\\', '/'));
			if (start.matches()) {
				errors.add(new CompileError(start.group(1), Integer.parseInt(start.group(2)), start.group(3)));
			} else if (!errors.isEmpty() && !line.startsWith("[")) {
				CompileError last = errors.removeLast();
				errors.add(new CompileError(last.file(), last.line(), last.message() + "\n" + line.strip()));
			}
		}
		return errors.stream().distinct().toList();
	}

	boolean isInMain() {
		return file.startsWith(MAIN);
	}

	static Set<String> namesIn(List<CompileError> errors) {
		Set<String> names = new TreeSet<>();
		errors.forEach(error -> NAME.matcher(error.message()).results()
				.forEach(match -> Stream.of(1, 2, 3, 4).map(match::group).filter(each -> each != null).forEach(names::add)));
		return names;
	}

	// Hatada adı geçen proje sınıfları.
	static Set<String> typesIn(List<CompileError> errors) {
		Set<String> types = new TreeSet<>();
		errors.forEach(error -> TYPE.matcher(error.message()).results().forEach(match -> types.add(match.group())));
		return types;
	}

	@Override
	public String toString() {
		return "satır " + line + ": " + message;
	}
}
