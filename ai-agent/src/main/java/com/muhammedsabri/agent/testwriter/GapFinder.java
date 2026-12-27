// P-13.9 – Test yazılacak boşlukları mutasyon testinin raporundan seçer
package com.muhammedsabri.agent.testwriter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.JavaSource;
import com.muhammedsabri.agent.explore.ChangedCode;

public class GapFinder {

	private static final String REACHED = "SURVIVED";
	private static final String UNREACHED = "NO_COVERAGE";

	private static final Comparator<CodeGap> MOST_IMPORTANT_FIRST = Comparator.comparing((CodeGap gap) -> !gap.isChanged())
			.thenComparing(gap -> !gap.hasUnreachedLine())
			.thenComparing(gap -> -gap.mutants().size())
			.thenComparing(CodeGap::className).thenComparing(CodeGap::method);

	private GapFinder() {
	}

	// Bütün boşluklar, önemliden önemsize. Aynı metodun bozmaları tek boşluktur: onları tek test kapatabilir.
	// sources: src/main/java.
	public static List<CodeGap> all(Path report, Path sources, ChangedCode changes) {
		NodeList mutations = Xml.read(report).getElementsByTagName("mutation");
		// PIT hiçbir şey bozmadıysa "eksik yok" denemez, rapor işe yaramaz.
		if (mutations.getLength() == 0) {
			throw new AgentException("Mutasyon raporu boş: " + report);
		}
		Map<String, Map<String, List<Mutant>>> byMethod = new TreeMap<>();
		Map<String, CompilationUnit> files = new HashMap<>();
		for (int i = 0; i < mutations.getLength(); i++) {
			Element mutation = (Element) mutations.item(i);
			String status = mutation.getAttribute("status");
			if (status.equals(REACHED) || status.equals(UNREACHED)) {
				String className = outerClass(text(mutation, "mutatedClass"));
				int line = Integer.parseInt(text(mutation, "lineNumber"));
				CompilationUnit file = files.computeIfAbsent(className,
						name -> JavaSource.read(sources.resolve(name.replace('.', '/') + ".java")));
				byMethod.computeIfAbsent(className, key -> new TreeMap<>())
						.computeIfAbsent(methodAt(file, line, text(mutation, "mutatedMethod")), key -> new ArrayList<>())
						.add(new Mutant(line, text(mutation, "description"), status.equals(REACHED)));
			}
		}
		List<CodeGap> gaps = new ArrayList<>();
		byMethod.forEach((className, methods) -> methods.forEach((method, mutants) -> {
			mutants.sort(Comparator.comparingInt(Mutant::line));
			gaps.add(new CodeGap(className, method, List.copyOf(mutants), changes.touches(className)));
		}));
		gaps.sort(MOST_IMPORTANT_FIRST);
		return List.copyOf(gaps);
	}

	// Her sınıftan en fazla bir boşluk: testi hiç olmayan tek bir sınıf bütün hakkı kullanmasın.
	public static List<CodeGap> onePerClass(List<CodeGap> gaps) {
		Set<String> classes = new HashSet<>();
		return gaps.stream().filter(gap -> classes.add(gap.className())).toList();
	}

	private static String text(Element mutation, String name) {
		return mutation.getElementsByTagName(name).item(0).getTextContent();
	}

	private static String outerClass(String className) {
		int inner = className.indexOf('$');
		return inner < 0 ? className : className.substring(0, inner);
	}

	// Lambda'daki kod ayrı bir metoda derlenir ve adı derleyiciye göre değişir ("lambda$list$2", "lambda$7"). Satır
	// numarası değişmez. Metodun dışında duran bir satırda (alanın ilk değeri) PIT'in verdiği ad kalır.
	private static String methodAt(CompilationUnit file, int line, String compiledName) {
		return file.findFirst(CallableDeclaration.class,
				method -> method.getRange().filter(range -> range.begin.line <= line && line <= range.end.line).isPresent())
				.map(method -> method.getNameAsString()).orElse(compiledName);
	}
}
