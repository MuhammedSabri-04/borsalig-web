// P-13.9 – Boşluk seçiminin testleri
package com.muhammedsabri.agent.testwriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.explore.ChangedCode;

class GapFinderTest {

	private static final ChangedCode NO_CHANGES = ChangedCode.none("--base-sha verilmedi");

	@TempDir
	private Path dir;

	private Path sources;

	@BeforeEach
	void setUp() throws IOException {
		sources = Files.createDirectories(dir.resolve("java"));
		Files.createDirectories(sources.resolve("com/x"));
	}

	@Test
	@DisplayName("NFR-CI-09 sadece testlerin fark etmediği bozmalar boşluktur, aynı metottakiler tek boşlukta toplanır")
	void groupsUnnoticedMutantsByMethod() throws Exception {
		source("OrderServiceImpl", """
				class OrderServiceImpl {
					void buy() { }
					void sell() { }
					void cancel() {
						one();
						two();
					}
				}
				""");
		Path report = report(mutation("KILLED", "OrderServiceImpl", "buy", 2),
				mutation("TIMED_OUT", "OrderServiceImpl", "sell", 3), mutation("SURVIVED", "OrderServiceImpl", "cancel", 6),
				mutation("NO_COVERAGE", "OrderServiceImpl", "cancel", 5));

		List<CodeGap> gaps = GapFinder.all(report, sources, NO_CHANGES);

		assertEquals(List.of(new CodeGap("com.x.OrderServiceImpl", "cancel",
				List.of(new Mutant(5, "bozma", false), new Mutant(6, "bozma", true)), false)), gaps);
		assertEquals("OrderServiceImpl#cancel: 2 bozma fark edilmedi, satır 5, 6, hiçbir unit testin uğramadığı satır var",
				gaps.getFirst().toString());
	}

	@Test
	@DisplayName("NFR-CI-09 lambda ve iç sınıftaki bozma, derleyici ona ne ad verirse versin yazıldığı metoda sayılır")
	void findsMethodByLine() throws Exception {
		source("LeagueServiceImpl", """
				class LeagueServiceImpl {
					Runnable field = () -> run();
					LeagueServiceImpl() { }
					void list() {
						each(row -> show(row));
					}
					class Row {
						void toDto() { }
					}
				}
				""");
		Path report = report(mutation("SURVIVED", "LeagueServiceImpl", "list", 4),
				mutation("SURVIVED", "LeagueServiceImpl", "lambda$list$2", 5), mutation("SURVIVED", "LeagueServiceImpl", "lambda$7", 5),
				mutation("SURVIVED", "LeagueServiceImpl$Row", "toDto", 8), mutation("SURVIVED", "LeagueServiceImpl", "lambda$new$0", 2),
				mutation("SURVIVED", "LeagueServiceImpl", "&lt;init&gt;", 3));

		List<CodeGap> gaps = GapFinder.all(report, sources, NO_CHANGES);

		assertEquals(List.of("LeagueServiceImpl#list", "LeagueServiceImpl#LeagueServiceImpl", "LeagueServiceImpl#lambda$new$0",
				"LeagueServiceImpl#toDto"), names(gaps));
		assertEquals(3, gaps.getFirst().mutants().size());
	}

	@Test
	@DisplayName("NFR-CI-09 öncelik: yeni değişen dosya, sonra testin uğramadığı satır, sonra bozma sayısı")
	void sortsByImportance() throws Exception {
		for (String name : List.of("A", "B", "C", "D")) {
			source(name, "class " + name + " {\n\tint value;\n}\n");
		}
		Path report = report(mutation("SURVIVED", "A", "one", 1),
				mutation("SURVIVED", "B", "two", 1), mutation("SURVIVED", "B", "two", 2),
				mutation("NO_COVERAGE", "C", "unreached", 1),
				mutation("SURVIVED", "D", "changed", 1));

		List<CodeGap> gaps = GapFinder.all(report, sources, ChangedCode.of("+++ b/src/main/java/com/x/D.java\n"));

		assertEquals(List.of("D#changed", "C#unreached", "B#two", "A#one"), names(gaps));
		assertTrue(gaps.getFirst().toString().endsWith("satır 1, dosya yeni değişti"), gaps.getFirst().toString());
	}

	@Test
	@DisplayName("NFR-CI-09 bir sınıftan sadece en önemli boşluk alınır")
	void choosesOnePerClass() throws Exception {
		for (String name : List.of("A", "B", "C", "D")) {
			source(name, "class " + name + " {\n\tint value;\n}\n");
		}
		Path report = report(mutation("NO_COVERAGE", "A", "first", 1), mutation("NO_COVERAGE", "A", "first", 2),
				mutation("NO_COVERAGE", "A", "second", 3), mutation("SURVIVED", "B", "b", 1),
				mutation("SURVIVED", "C", "c", 1), mutation("SURVIVED", "D", "d", 1));

		assertEquals(List.of("A#first", "B#b", "C#c", "D#d"), names(GapFinder.onePerClass(GapFinder.all(report, sources, NO_CHANGES))));
	}

	@Test
	@DisplayName("NFR-CI-09 her bozma yakalanmışsa boşluk yoktur, bu bir hata değildir")
	void findsNothingWhenEverythingIsCaught() throws Exception {
		assertEquals(List.of(), GapFinder.all(report(mutation("KILLED", "A", "a", 1)), sources, NO_CHANGES));
	}

	@Test
	@DisplayName("NFR-CI-06 olmayan, bozuk veya boş rapor \"eksik yok\" sayılmaz")
	void failsOnUnusableReport() throws Exception {
		assertThrows(AgentException.class, () -> GapFinder.all(dir.resolve("yok.xml"), sources, NO_CHANGES));
		assertThrows(AgentException.class, () -> GapFinder.all(write("<mutations><mutation>"), sources, NO_CHANGES));
		assertThrows(AgentException.class, () -> GapFinder.all(report(), sources, NO_CHANGES));
		Path unknownClass = report(mutation("SURVIVED", "Yok", "a", 1));
		assertThrows(AgentException.class, () -> GapFinder.all(unknownClass, sources, NO_CHANGES));
	}

	@Test
	@DisplayName("NFR-SEC-02 rapor başka bir dosyanın içeriğini okutamaz")
	void rejectsExternalContent() throws Exception {
		Path report = write("<!DOCTYPE m [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><mutations>"
				+ mutation("SURVIVED", "A", "&e;", 1) + "</mutations>");
		assertThrows(AgentException.class, () -> GapFinder.all(report, sources, NO_CHANGES));
	}

	@Test
	@DisplayName("NFR-CI-09 değişen sınıf tam yoluyla tanınır: benzer adlı, test ya da silinen dosya sayılmaz")
	void recognizesChangedClass() {
		assertTrue(ChangedCode.of("+++ b/src/main/java/com/x/OrderServiceImpl.java\n").touches("com.x.OrderServiceImpl"));
		assertFalse(ChangedCode.of("+++ b/src/main/java/com/x/BigOrderServiceImpl.java\n").touches("com.x.OrderServiceImpl"));
		assertFalse(ChangedCode.of("+++ b/src/test/java/com/x/OrderServiceImpl.java\n").touches("com.x.OrderServiceImpl"));
		assertFalse(ChangedCode.of("--- a/src/main/java/com/x/OrderServiceImpl.java\n+++ /dev/null\n")
				.touches("com.x.OrderServiceImpl"));
		assertFalse(NO_CHANGES.touches("com.x.OrderServiceImpl"));
	}

	private static List<String> names(List<CodeGap> gaps) {
		return gaps.stream().map(gap -> gap.simpleName() + "#" + gap.method()).toList();
	}

	private static String mutation(String status, String className, String method, int line) {
		return "<mutation status='" + status + "'><mutatedClass>com.x." + className + "</mutatedClass><mutatedMethod>" + method
				+ "</mutatedMethod><lineNumber>" + line + "</lineNumber><description>bozma</description></mutation>";
	}

	private void source(String className, String code) throws IOException {
		Files.writeString(sources.resolve("com/x/" + className + ".java"), code);
	}

	private Path report(String... mutations) throws IOException {
		return write("<mutations>" + String.join("", mutations) + "</mutations>");
	}

	private Path write(String xml) throws IOException {
		return Files.writeString(dir.resolve("mutations.xml"), xml);
	}
}
