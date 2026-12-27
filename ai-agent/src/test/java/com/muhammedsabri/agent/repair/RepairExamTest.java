// P-13.11 – Onarılan testin sınavının testleri
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.analysis.TestCase;
import com.muhammedsabri.agent.repair.BrokenTest.Kind;
import com.muhammedsabri.agent.repair.RepairResult.Step;
import com.muhammedsabri.agent.testwriter.Build.Result;

class RepairExamTest {

	private static final String CLASS = FakeProject.CLASS;
	private static final String REPAIRED = FakeProject.CODE.replace("service.buy(", "service.placeOrder(");

	@TempDir
	private Path folder;
	private FakeProject project;

	@BeforeEach
	void createProject() {
		project = new FakeProject(folder);
	}

	// Sınav nasıl biterse bitsin.
	@AfterEach
	void fileIsRestored() {
		assertEquals(FakeProject.CODE, project.read(FakeProject.TEST));
	}

	private RepairResult take(State state) {
		Path file = project.root.resolve(FakeProject.TEST);
		BrokenTest broken = new BrokenTest(new TestCase(file, "OrderServiceImplTest", "buys", "", Set.of(), ""), Kind.FAILED, "", "", false, Set.of());
		return new RepairExam(project.root, project).take(
				Map.of(BrokenFile.of(project.root, file, List.of(new Verdict(broken, state)), List.of()), REPAIRED));
	}

	private Result healthy() {
		return project.report(CLASS, "buys", "sells");
	}

	@Test
	@DisplayName("NFR-CI-10 onarılan test derlenir, 3 kez geçer ve sınıf bozulunca kırılır")
	void passes() {
		project.answer = command -> {
			assertEquals(REPAIRED, project.read(FakeProject.TEST));
			return command.startsWith("surefire") ? healthy() : command.startsWith("-Pmutasyon") ? project.mutations("buys", "sells") : FakeProject.OK;
		};
		assertEquals(RepairResult.passed("3 kez geçti, OrderServiceImpl bozulunca 2 test kırıldı"), take(State.TEST_OUTDATED));
		String run = "surefire:test -Dtest=" + CLASS + "#buys+sells";
		assertEquals(List.of("test-compile", run, run, run), project.commands.subList(0, 4));
		assertTrue(project.commands.get(4).startsWith("-Pmutasyon pitest:mutationCoverage "
				+ "-DtargetClasses=com.muhammedsabri.service.impl.OrderServiceImpl -DtargetTests=" + CLASS + " -DincludedTestMethods=buys,sells "));
	}

	@Test
	@DisplayName("NFR-CI-10 beklenti tutmazsa LLM'e bir hak daha verilmez, başka bir hatada verilir")
	void stopsOnBrokenExpectation() {
		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys failure 98997 geldi", "sells") : FakeProject.OK;
		assertEquals(RepairResult.codeSuspect("OrderServiceImplTest buys: java.lang.AssertionError 98997 geldi"), take(State.TEST_OUTDATED));

		project.answer = command -> command.startsWith("surefire") ? project.report(CLASS, "buys error mock eksik", "sells") : FakeProject.OK;
		RepairResult result = take(State.TEST_OUTDATED);
		assertEquals(Step.RETRY, result.step());
		assertTrue(result.problems().get(project.root.resolve(FakeProject.TEST)).contains("mock eksik"));
	}

	@Test
	@DisplayName("NFR-CI-10 derlenmeyen onarımın hatası LLM'e döner, başka dosya derlenmiyorsa onarım durur")
	void reportsCompileErrors() {
		project.answer = command -> FakeProject.compileError(FakeProject.TEST, 16, "cannot find symbol");
		assertEquals(Map.of(project.root.resolve(FakeProject.TEST), "Derlenmedi:\nsatır 16: cannot find symbol"),
				take(State.TEST_OUTDATED).problems());
		project.answer = command -> FakeProject.compileError("src/test/java/com/muhammedsabri/OtherTest.java", 3, "x");
		assertEquals(Step.STOP, take(State.TEST_OUTDATED).step());
	}

	@Test
	@DisplayName("NFR-CI-10 yeniden yazılan her test bir bozma yakalamalıdır, onarılanlardan biri yeter")
	void rejectsUselessTest() {
		project.answer = command -> command.startsWith("surefire") ? healthy() : command.startsWith("-Pmutasyon") ? project.mutations("sells")
				: FakeProject.OK;
		assertEquals(Step.PASSED, take(State.TEST_OUTDATED).step());
		RepairResult rewritten = take(State.RULE_CHANGED);
		assertEquals(Step.RETRY, rewritten.step());
		assertTrue(rewritten.message().endsWith("buys"), rewritten.message());

		project.answer = command -> command.startsWith("surefire") ? healthy() : command.startsWith("-Pmutasyon") ? project.mutations()
				: FakeProject.OK;
		assertEquals(Step.STOP, take(State.TEST_OUTDATED).step());
	}

	@Test
	@DisplayName("NFR-CI-10 PIT çalışamazsa her testin son beklentisi yanlış yapılır, hepsi kırılmalıdır")
	void breaksExpectations() {
		project.answer = command -> {
			boolean isWrong = project.read(FakeProject.TEST).contains("isNotEqualTo");
			return command.startsWith("-Pmutasyon") ? FakeProject.FAILED : !command.startsWith("surefire") ? FakeProject.OK
					: isWrong ? project.report(CLASS, "buys failure x", "sells failure x") : healthy();
		};
		assertEquals("3 kez geçti, 2 testin beklenen değeri yanlış yapılınca hepsi kırıldı", take(State.TEST_OUTDATED).message());

		project.answer = command -> command.startsWith("-Pmutasyon") ? FakeProject.FAILED : command.startsWith("surefire") ? healthy()
				: FakeProject.OK;
		assertEquals(Step.STOP, take(State.TEST_OUTDATED).step());
	}

	@Test
	@DisplayName("NFR-CI-10 Maven çökse de eski dosya geri konur")
	void restoresAfterCrash() {
		project.answer = command -> {
			throw new AgentException("Maven çalıştırılamadı");
		};
		assertThrows(AgentException.class, () -> take(State.TEST_OUTDATED));
	}
}
