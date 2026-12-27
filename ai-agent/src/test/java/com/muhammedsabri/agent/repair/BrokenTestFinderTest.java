// P-13.11 – Kırılan testi bulma ve ayırma kurallarının testleri
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.repair.BrokenTest.Kind;
import com.muhammedsabri.agent.repair.BrokenTestFinder.Found;

class BrokenTestFinderTest {

	private static final String CLASS = FakeProject.CLASS;

	@TempDir
	private Path folder;
	private FakeProject project;

	@BeforeEach
	void createProject() {
		project = new FakeProject(folder);
	}

	private Found find() {
		return new BrokenTestFinder(project.root, project, new RuleChanges(Map.of(), null), TestIdChanges.of(""))
				.find(project.root.resolve("target/surefire-reports"), project.root.resolve("target/e2e"));
	}

	private static State state(Kind kind, boolean hasPassed, String rule) {
		Requirements old = Requirements.of(List.of("| FR-TRD-01 | Alım | — | Komisyon binde 1 | — |", "| FR-TRD-02 | Satım | — | Aynı | A |"), "eski");
		Requirements now = Requirements.of(List.of("| FR-TRD-01 | Alım | — | Komisyon binde 2 | — |", "| FR-TRD-02 | Satım | — | Aynı | B |",
				"| FR-TRD-03 | Yeni | — | Yeni kural | — |"), "yeni");
		TestCase test = new TestCase(Path.of("ATest.java"), "ATest", "a", "", rule == null ? Set.of() : Set.of(rule), "");
		return new Classifier(RuleChanges.between(old, now), null).stateOf(new BrokenTest(test, kind, "", "", hasPassed, Set.of()));
	}

	@Test
	@DisplayName("NFR-CI-10 beş ayırma kuralı sırasıyla uygulanır")
	void classifies() {
		assertEquals(State.UNSTABLE, state(Kind.FAILED, true, "FR-TRD-01"));
		assertEquals(State.CODE_BROKEN, state(Kind.MAIN_NOT_COMPILED, false, "FR-TRD-01"));
		assertEquals(State.RULE_CHANGED, state(Kind.FAILED, false, "FR-TRD-01"));
		assertEquals(State.RULE_CHANGED, state(Kind.TEST_NOT_COMPILED, false, "FR-TRD-01"));
		assertEquals(State.TEST_OUTDATED, state(Kind.TEST_NOT_COMPILED, false, "FR-TRD-02"));
		assertEquals(State.CODE_BROKEN, state(Kind.FAILED, false, "FR-TRD-02"));
	}

	@Test
	@DisplayName("NFR-CI-10 numarasız testin ve yeni eklenen gereksinimin beklentisi serbest kalmaz")
	void keepsUnnumberedAndNewRules() {
		assertEquals(State.CODE_BROKEN, state(Kind.FAILED, false, null));
		assertEquals(State.CODE_BROKEN, state(Kind.FAILED, false, "FR-TRD-03"));
	}

	@Test
	@DisplayName("NFR-CI-10 kırılan test 3 kez tekrarlanır, geçen test sonraki tekrarda çalışmaz")
	void repeatsBrokenTests() {
		project.report(CLASS, "buys failure beklenen 98998", "sells failure beklenen 101");
		project.answer = command -> !command.startsWith("surefire") ? FakeProject.OK
				: project.commands.size() == 3 ? project.report(CLASS, "buys failure x", "sells") : project.report(CLASS, "buys failure x");

		Found found = find();

		assertEquals(List.of("test-compile", "surefire:test -Dtest=" + CLASS + "#buys+sells", "surefire:test -Dtest=" + CLASS + "#buys+sells",
				"surefire:test -Dtest=" + CLASS + "#buys"), project.commands);
		assertEquals(List.of(false, true), found.tests().stream().map(BrokenTest::hasPassed).toList());
		BrokenTest first = found.tests().getFirst();
		assertEquals("AssertionError: beklenen 98998\nat com.muhammedsabri.unit.X.y(X.java:9)", first.failure());
		assertEquals("10:01 ERROR komisyon hesaplanamadı", first.log());
	}

	@Test
	@DisplayName("NFR-CI-10 parametreli testin bir satırı bile kırılıyorsa test geçmiş sayılmaz")
	void needsAllRowsToPass() {
		project.report(CLASS, "buys(int)[1] failure x");
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys(int)[1]", "buys(int)[2] failure x")
				: FakeProject.OK;
		assertFalse(find().tests().getFirst().hasPassed());
	}

	@Test
	@DisplayName("NFR-CI-10 hiç başlayamayan sınıfın bütün testleri kırılmıştır, silinmiş testin eski raporu sayılmaz")
	void readsClassFailuresAndSkipsOldReports() {
		project.report(CLASS, " error başlayamadı");
		project.report("com.muhammedsabri.unit.GoneTest", "a failure x");
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys failure x", "sells failure x") : FakeProject.OK;
		assertEquals(List.of("OrderServiceImplTest#buys", "OrderServiceImplTest#sells"),
				find().tests().stream().map(BrokenTest::name).toList());
	}

	@Test
	@DisplayName("NFR-CI-10 src/main derlenmiyorsa testlere bakılmaz")
	void reportsBrokenMainCode() {
		String file = "src/main/java/com/muhammedsabri/service/impl/OrderServiceImpl.java";
		project.answer = command -> FakeProject.compileError(file, 2, "';' expected");
		Found found = find();
		assertEquals(1, found.tests().size());
		assertEquals(Kind.MAIN_NOT_COMPILED, found.tests().getFirst().kind());
		assertEquals("OrderServiceImpl", found.tests().getFirst().name());
		assertEquals("satır 2: ';' expected", found.tests().getFirst().failure());
	}

	@Test
	@DisplayName("NFR-CI-10 derleme hatası içinde durduğu testin, test dışındaysa sınıfın bütün testlerinindir")
	void findsTestOfCompileError() {
		int line = FakeProject.CODE.lines().toList().indexOf("\t\tassertThat(service.sell(7L)).isEqualTo(\"101\");") + 1;
		String message = "cannot find symbol\n  symbol:   method sell(long)\n  location: variable service of type com.muhammedsabri.service.impl.OrderServiceImpl";
		project.answer = command -> FakeProject.compileError(FakeProject.TEST, line, message);
		Found found = find();
		assertEquals(List.of("OrderServiceImplTest#sells"), found.tests().stream().map(BrokenTest::name).toList());
		assertEquals(Set.of("sell"), CompileError.namesIn(found.errors()));
		assertEquals(Set.of("com.muhammedsabri.service.impl.OrderServiceImpl"), CompileError.typesIn(found.errors()));

		project.answer = command -> FakeProject.compileError(FakeProject.TEST, 9, "cannot find symbol");
		assertEquals(2, find().tests().size());
	}

	@Test
	@DisplayName("NFR-CI-10 derleyicinin bulamadığı sabit değiştirilebilir ad sayılmaz")
	void doesNotFreeConstants() {
		assertEquals(Set.of("DtoOrder", "OrderMapper", "find"), CompileError.namesIn(List.of(
				new CompileError("a", 1, "cannot find symbol\nsymbol:   variable FILLED"),
				new CompileError("a", 2, "cannot find symbol\nsymbol:   variable OrderMapper"),
				new CompileError("a", 3, "constructor DtoOrder in record com.x.DtoOrder cannot be applied to given types;"),
				new CompileError("a", 4, "no suitable method found for find(int)"))));
	}

	@Test
	@DisplayName("NFR-CI-10 Docker kapalıysa test kod hatası sanılmaz, ajan çalışamadım der")
	void stopsWithoutDocker() {
		project.report(CLASS, "buys error x");
		project.answer = command -> {
			if (command.equals("test-compile")) {
				return FakeProject.OK;
			}
			project.write("target/surefire-reports/TEST-" + CLASS + ".xml", "<testsuite><testcase name='buys'><error>"
					+ "Could not find a valid Docker environment</error></testcase></testsuite>");
			return FakeProject.FAILED;
		};
		assertTrue(assertThrows(AgentException.class, this::find).getMessage().contains("Docker"));
	}

	@Test
	@DisplayName("NFR-CI-10 20'den fazla kırılan testin kalanı sadece adıyla yazılır")
	void limitsRepeats() {
		StringBuilder code = new StringBuilder("package com.muhammedsabri.unit.service;\nclass OrderServiceImplTest {\n");
		IntStream.range(0, 23).forEach(i -> code.append("\t@Test\n\tvoid t").append(i).append("() {\n\t}\n"));
		project.write(FakeProject.TEST, code + "}\n");
		project.report(CLASS, IntStream.range(0, 23).mapToObj(i -> "t" + i + " failure x").toArray(String[]::new));
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "t0 failure x") : FakeProject.OK;
		Found found = find();
		assertEquals(20, found.tests().size());
		assertEquals(List.of("OrderServiceImplTest#t20", "OrderServiceImplTest#t21", "OrderServiceImplTest#t22"), found.others());
	}
}
