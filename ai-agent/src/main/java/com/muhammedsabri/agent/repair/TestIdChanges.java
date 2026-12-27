// P-13.12 – Arayüzde adı değişen data-testid'ler, git farkından ve LLM olmadan bulunur
package com.muhammedsabri.agent.repair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.Git;

public class TestIdChanges {

	static final String FOLDER = "frontend/src";

	// data-testid="x", testid={`x-${id}`}, testid: 'x', rowTestid={(row) => `x-${row.id}`}
	private static final Pattern START = Pattern.compile("(?i)testid['\"]?\\s*[=:]\\s*(?=[{'\"`])");
	private static final Pattern QUOTED = Pattern.compile("`[^`]*`|'[^']*'|\"[^\"]*\"");
	// Java kodunda boşluksuz bir metin.
	private static final Pattern TEXT = Pattern.compile("\"([^\"\\s]+)\"");
	private static final String HOLE = "\\$\\{[^}]*}";

	// Farkın bir parçası: aynı yerde silinen ve eklenen satırlar.
	private record Hunk(List<String> removed, List<String> added) {
	}

	// Koddaki bir kimlik yazımı. parts: değişkenlerin arasındaki sabit parçalar, `order-row-${id}` → "order-row-" ve "".
	private record Spelling(List<String> parts) {

		static Spelling of(String text) {
			return new Spelling(List.of(text.split(HOLE, -1)));
		}

		boolean isFixed() {
			return parts.size() == 1;
		}

		// `${testid}-submit`: ortak bileşenin aldığı kimliğe eklediği son.
		boolean isEnding() {
			return parts.size() == 2 && parts.getFirst().isEmpty() && parts.getLast().startsWith("-");
		}

		int length() {
			return parts.stream().mapToInt(String::length).sum();
		}

		// testId bu yazımdan çıkıyorsa değişken kısımları, çıkmıyorsa null. Sadece başı yazılmışsa ("order-row-") boş liste.
		List<String> valuesIn(String testId, Set<String> endings) {
			if (parts.getFirst().isEmpty()) {
				return null;
			}
			if (testId.equals(parts.getFirst())) {
				return List.of();
			}
			String end = isFixed() ? "(" + endings.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")" : "";
			if (isFixed() && endings.isEmpty()) {
				return null;
			}
			Matcher matcher = Pattern.compile(parts.stream().map(Pattern::quote).collect(Collectors.joining("(.+)")) + end)
					.matcher(testId);
			return !matcher.matches() ? null
					: Stream.iterate(1, i -> i <= matcher.groupCount(), i -> i + 1).map(matcher::group).toList();
		}

		// Aynı değerlerle bu yazımdan çıkan kimlik. Değişken sayısı farklıysa null.
		String with(List<String> values, int parts) {
			if (this.parts.size() != parts || this.parts.getFirst().isEmpty()) {
				return null;
			}
			if (values.isEmpty()) {
				return this.parts.getFirst();
			}
			StringBuilder testId = new StringBuilder();
			for (int i = 0; i < this.parts.size(); i++) {
				testId.append(this.parts.get(i)).append(i < values.size() ? values.get(i) : "");
			}
			return testId.toString();
		}
	}

	private final String diff;
	private final String note;
	private final List<Hunk> hunks;
	private final Set<Spelling> now;
	private final Set<Spelling> old;
	private final Set<String> endings;

	// note: fark neden okunamadı, okunduysa null.
	private TestIdChanges(String diff, String note, List<String> code) {
		this.diff = diff;
		this.note = note;
		this.hunks = hunksOf(diff);
		List<Spelling> now = spellingsIn(code);
		List<Spelling> added = spellingsIn(hunks.stream().flatMap(each -> each.added().stream()).toList());
		List<Spelling> removed = spellingsIn(hunks.stream().flatMap(each -> each.removed().stream()).toList());
		this.now = new HashSet<>(now);
		// Eski kod ayrıca okunmaz: bugünkü koddan eklenenler çıkarılır, silinenler konur.
		List<Spelling> old = new ArrayList<>(now);
		added.forEach(old::remove);
		old.addAll(removed);
		this.old = new HashSet<>(old);
		this.endings = Stream.concat(old.stream(), now.stream()).filter(Spelling::isEnding).map(each -> each.parts().getLast())
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	public static TestIdChanges since(Path project, String baseSha) {
		// Satırlar arası boşluk verilmez: komşu satırlar farkı büyütür, "aynı yer" anlamını kaybederdi.
		Git.Output diff = Git.diff(project, baseSha, 0, FOLDER);
		return new TestIdChanges(diff.text(), diff.error(), diff.error() == null ? code(project.resolve(FOLDER)) : List.of());
	}

	static TestIdChanges of(String diff, String... code) {
		return new TestIdChanges(diff, null, Stream.of(code).flatMap(String::lines).toList());
	}

	private static List<String> code(Path folder) {
		if (!Files.isDirectory(folder)) {
			return List.of();
		}
		try (Stream<Path> files = Files.walk(folder)) {
			return files.filter(file -> file.toString().matches(".*\\.jsx?")).sorted()
					.flatMap(file -> BrokenTestFinder.read(file).lines()).toList();
		} catch (IOException e) {
			throw new AgentException("Arayüzün kodu okunamadı: " + folder, e);
		}
	}

	private static List<Hunk> hunksOf(String diff) {
		List<Hunk> hunks = new ArrayList<>();
		boolean isInside = false;
		for (String line : diff.lines().toList()) {
			if (line.startsWith("@@")) {
				hunks.add(new Hunk(new ArrayList<>(), new ArrayList<>()));
				isInside = true;
			} else if (line.startsWith("diff --git ")) {
				isInside = false;
			} else if (isInside && line.startsWith("-")) {
				hunks.getLast().removed().add(line.substring(1).strip());
			} else if (isInside && line.startsWith("+")) {
				hunks.getLast().added().add(line.substring(1).strip());
			}
		}
		return hunks;
	}

	private static List<Spelling> spellingsIn(List<String> lines) {
		List<Spelling> all = new ArrayList<>();
		for (String line : lines) {
			Matcher start = START.matcher(line);
			while (start.find()) {
				quotedIn(valueAt(line, start.end())).stream().filter(text -> !text.isEmpty()).map(Spelling::of).forEach(all::add);
			}
		}
		return all;
	}

	// Tırnaklı metin ya da {…} bloğunun tamamı, satır bitmişse kalanı.
	private static String valueAt(String line, int start) {
		if (line.charAt(start) != '{') {
			Matcher quoted = QUOTED.matcher(line).region(start, line.length());
			return quoted.lookingAt() ? quoted.group() : "";
		}
		int depth = 0;
		for (int i = start; i < line.length(); i++) {
			depth += line.charAt(i) == '{' ? 1 : line.charAt(i) == '}' ? -1 : 0;
			if (depth == 0) {
				return line.substring(start, i + 1);
			}
		}
		return line.substring(start);
	}

	private static List<String> quotedIn(String text) {
		return QUOTED.matcher(text).results().map(MatchResult::group).map(each -> each.substring(1, each.length() - 1)).toList();
	}

	// Kimliğin adı değiştiyse yeni adı olabilecekler. Boşsa değişmemiş, silinmiş ya da kanıtlanamıyor.
	public List<String> candidates(String testId) {
		Spelling was = spellingOf(testId);
		if (was == null) {
			return List.of();
		}
		List<String> values = was.valuesIn(testId, endings);
		Stream<String> found = now.contains(was) ? hunks.stream().flatMap(hunk -> changedValues(hunk, was, values))
				: hunks.stream().filter(hunk -> spellingsIn(hunk.removed()).contains(was))
						.flatMap(hunk -> spellingsIn(hunk.added()).stream()).filter(each -> !old.contains(each))
						.map(each -> each.with(values, was.parts().size()));
		return found.filter(Objects::nonNull).filter(each -> !each.equals(testId)).distinct().toList();
	}

	// Bu değişiklikte silinmiş, aynı yere yenisi konmamış.
	public boolean isDeleted(String testId) {
		Spelling was = spellingOf(testId);
		return note == null && was != null && !now.contains(was) && candidates(testId).isEmpty();
	}

	// Kodda tırnak içinde yazan, adı değişmiş kimlikler ve yeni adı olabilecekler.
	public Map<String, List<String>> renamedIn(String code) {
		Map<String, List<String>> renamed = new LinkedHashMap<>();
		TEXT.matcher(code).results().map(each -> each.group(1)).distinct().forEach(text -> {
			List<String> candidates = candidates(text);
			if (!candidates.isEmpty()) {
				renamed.put(text, candidates);
			}
		});
		return renamed;
	}

	// Kimliğin eski kodda çıktığı yazım, birkaç tane varsa en belirgini. Yeni kod da aynı kimliği üretiyorsa null.
	private Spelling spellingOf(String testId) {
		boolean isStillThere = now.stream().filter(each -> each.isFixed() || !old.contains(each))
				.anyMatch(each -> each.valuesIn(testId, endings) != null);
		return isStillThere ? null : old.stream().filter(each -> each.valuesIn(testId, endings) != null)
				.max(Comparator.comparingInt(Spelling::length)).orElse(null);
	}

	// Şablon duruyor ama içine giren değer değişmiş: menüde { name: 'markets' } → { name: 'piyasalar' }, kimlik `nav-${name}`.
	// Satırda sadece o değer değişmiş olmalıdır.
	private static Stream<String> changedValues(Hunk hunk, Spelling spelling, List<String> values) {
		return hunk.removed().stream().flatMap(before -> hunk.added().stream().map(after -> onlyChange(before, after)))
				.filter(Objects::nonNull).filter(change -> values.contains(change.getFirst()))
				.map(change -> spelling.with(values.stream().map(each -> each.equals(change.getFirst()) ? change.getLast() : each).toList(),
						spelling.parts().size()));
	}

	// İki satır tek bir tırnaklı metinde ayrılıyorsa eski ve yeni metin, yoksa null.
	private static List<String> onlyChange(String before, String after) {
		List<String> was = quotedIn(before);
		List<String> is = quotedIn(after);
		if (was.size() != is.size() || !QUOTED.matcher(before).replaceAll("").equals(QUOTED.matcher(after).replaceAll(""))) {
			return null;
		}
		List<Integer> changed = Stream.iterate(0, i -> i < was.size(), i -> i + 1).filter(i -> !was.get(i).equals(is.get(i))).toList();
		return changed.size() == 1 ? List.of(was.get(changed.getFirst()), is.get(changed.getFirst())) : null;
	}

	// Hatanın yanına yazılacak bilgi.
	public String describe(String testId) {
		if (note != null) {
			return "Arayüzün eski kodu okunamadı, " + testId + " kimliğinin değişip değişmediği bilinmiyor: " + note;
		}
		List<String> candidates = candidates(testId);
		if (!candidates.isEmpty()) {
			return testId + " kimliği arayüzde artık yok, aynı yere eklenen: " + String.join(", ", candidates);
		}
		if (isDeleted(testId)) {
			return testId + " kimliği bu değişiklikte silinmiş, aynı yere yenisi konmamış";
		}
		return testId + (spellingOf(testId) != null || now.stream().anyMatch(each -> each.valuesIn(testId, endings) != null)
				? " kimliği arayüzün kodunda duruyor, eleman sayfada beklendiği gibi değil" : " kimliği arayüzün kodunda bulunamadı");
	}

	public String diff() {
		return diff;
	}

	public String note() {
		return note;
	}
}
