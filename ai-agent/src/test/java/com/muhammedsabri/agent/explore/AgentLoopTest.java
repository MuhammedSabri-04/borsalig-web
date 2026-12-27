// P-13.5 – Ajan döngüsünün testleri
package com.muhammedsabri.agent.explore;

import static com.muhammedsabri.agent.llm.ScriptedLlm.call;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Call;
import com.muhammedsabri.agent.FakeServer.Reply;
import com.muhammedsabri.agent.analysis.TestCatalog;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.explore.GoalResult.End;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.ScriptedLlm;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.referee.Finding.Type;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.UserMessage;

class AgentLoopTest {

	private static final ToolExecutionRequest BUY = call("place_order",
			Map.of("user", "yatirimci1", "symbol", "THYAO", "side", "BUY", "quantity", 1));
	private static final ToolExecutionRequest SUSPECT = call("report_suspicion",
			Map.of("requirement", "FR-TRD-08", "expected", "400", "actual", "200"));

	private final Requirements requirements = Requirements.read(RequirementsTest.FILE);
	private final FakeBorsalig borsalig = new FakeBorsalig();
	private final ScriptedLlm llm = new ScriptedLlm();
	private final List<GoalResult> heard = new ArrayList<>();
	// true ise verilen emir nakdi eksiye düşürür, yani uygulama bozuktur.
	private boolean orderBreaksCash;
	// Bozukluk bu sayıda emirden sonra kaybolur: bazen çıkan hata.
	private int breaksLeft = Integer.MAX_VALUE;
	// Bu sayıda kayıttan sonra uygulama kayıt isteğine cevap veremez.
	private int appDiesAfterRegistrations = Integer.MAX_VALUE;
	private FakeServer server;

	@TempDir
	private Path testsDir;

	@BeforeEach
	void start() throws Exception {
		server = new FakeServer(this::answer);
		Files.writeString(testsDir.resolve("BosTest.java"), "class BosTest {}");
	}

	@AfterEach
	void stop() {
		server.close();
	}

	private Reply answer(Call call) {
		if (call.path().equals("/api/v1/auth/register")) {
			borsalig.cash = "100000.00";
			if (appDiesAfterRegistrations-- <= 0) {
				return FakeServer.error(503, "9999");
			}
		}
		if (orderBreaksCash && call.path().equals("/api/v1/orders") && breaksLeft-- > 0) {
			borsalig.cash = "-5.00";
		}
		return borsalig.apply(call);
	}

	@Test
	@DisplayName("NFR-CI-06 LLM araç ister, sonucu görür, bitirince hedef sonucuyla kaydedilir")
	void runsConversation() {
		plan("FR-TRD-08").calls(BUY, call("get_portfolio", Map.of("user", "yatirimci1"))).calls(BUY)
				.says("Erken bitti").says("Kural doğru");
		Exploration exploration = explore(30, llm);

		GoalResult first = exploration.goals().getFirst();
		assertEquals("FR-TRD-08", first.goal().requirement().no());
		assertEquals(End.DONE, first.end());
		assertEquals("Kural doğru", first.conclusion());
		assertEquals(4, first.turns());
		assertEquals(List.of("place_order", "get_portfolio", "place_order"),
				first.calls().stream().map(ToolCall::tool).toList());
		assertEquals(List.of("POST /api/v1/orders", "GET /api/v1/portfolios/22", "GET /api/v1/orders?status=PENDING&portfolioId=22",
				"POST /api/v1/orders"), first.steps().stream().map(step -> step.method() + " " + step.path()).toList()
						.stream().map(text -> text.replaceAll("(portfolios/|portfolioId=)\\d+", "$122")).toList());
		// 3 hedef: kalan ikisini Java tamamladı, sahte LLM hemen "bitti" dedi.
		assertEquals(3, exploration.goals().size());
		assertEquals(exploration.goals(), heard);
		assertEquals(List.of(), exploration.findings());
		assertNull(exploration.stopped());
		assertNull(exploration.unavailable());
	}

	@Test
	@DisplayName("NFR-CI-06 LLM gereksinimin metnini, başlangıç durumunu ve sadece o alanın adreslerini görür")
	void describesGoal() {
		plan("FR-WCH-01");
		explore(30, llm);
		String question = ((UserMessage) llm.questions().get(1).getLast()).singleText();
		assertTrue(question.contains("FR-WCH-01") && question.contains("Denenecek: dene FR-WCH-01"), question);
		assertTrue(question.contains("Saat 2026-12-21T10:00:00") && question.contains("THYAO (id 0) 310"), question);
		assertTrue(question.contains("POST /api/v1/watchlists {\"name\":"), question);
		assertTrue(!question.contains("/api/v1/leagues") && !question.contains("999999999"), question);
	}

	@Test
	@DisplayName("AC-13.8 / NFR-CI-06 hedef en fazla 8 adım sürer, sondan bir önceki cevapta LLM uyarılır")
	void stopsAtTurnLimit() {
		plan("FR-TRD-08");
		for (int i = 0; i < 8; i++) {
			llm.calls(BUY);
		}
		GoalResult first = explore(30, llm).goals().getFirst();
		assertEquals(End.TURN_LIMIT, first.end());
		assertEquals(8, first.turns());
		assertEquals(8, first.steps().size());
		// questions: 0 = hedef seçimi, 1-8 = bu hedef.
		String lastAnswer = llm.questions().get(8).getLast().toString();
		assertTrue(lastAnswer.contains("Son adımın"), lastAnswer);
	}

	@Test
	@DisplayName("NFR-CI-06 erken \"bitti\" diyen LLM bir kez geri çevrilir, ikincisi kabul edilir")
	void pushesBackOnce() {
		plan("FR-TRD-08").says("Denedim, doğru").calls(BUY).says("Şimdi gerçekten denedim");
		GoalResult first = explore(30, llm).goals().getFirst();
		assertEquals("Şimdi gerçekten denedim", first.conclusion());
		assertEquals(3, first.turns());
		assertTrue(llm.questions().get(2).getLast().toString().contains("Hedef henüz bitmedi"));
	}

	@Test
	@DisplayName("NFR-SEC-02 kaydedilen araç çağrısında LLM'in yazdığı şifre de görünmez")
	void masksPasswordInCalls() {
		ToolCall call = new ToolCall("http_request", "{\"body\":\"{\\\"email\\\":\\\"a@b.c\\\",\\\"password\\\":\\\"cok-gizli\\\"}\"}", "200");
		assertTrue(!call.toString().contains("cok-gizli") && call.toString().contains("a@b.c"), call.toString());
		assertEquals("t {\"oldPassword\": \"***\"} → 1 2", new ToolCall("t", "{\"oldPassword\": \"x\"}", "1\n2").toString());
	}

	@Test
	@DisplayName("NFR-CI-06 bir adımda 5'ten fazla araç çalışmaz, fazlası LLM'e hata olarak döner")
	void limitsCallsPerTurn() {
		plan("FR-TRD-08").calls(BUY, BUY, BUY, BUY, BUY, BUY, BUY).calls(BUY);
		GoalResult first = explore(4, llm).goals().getFirst();
		assertEquals(6, first.steps().size());
		List<String> answers = llm.toolAnswers();
		assertEquals(8, answers.size(), "Her çağrının bir cevabı var");
		assertTrue(answers.get(5).startsWith("HATA: çalıştırılmadı"), answers.get(5));
	}

	@Test
	@DisplayName("NFR-CI-06 bilinmeyen araç döngüyü durdurmaz")
	void survivesUnknownTool() {
		plan("FR-TRD-08").calls(call("drop_database", Map.of())).calls(BUY).says("tamam");
		GoalResult first = explore(30, llm).goals().getFirst();
		assertEquals(End.DONE, first.end());
		assertEquals(1, first.steps().size());
	}

	@Test
	@DisplayName("INV-01 / NFR-CI-06 nakit eksiye düşünce hedef o adımda RED ile biter, sonraki araçlar çalışmaz, hata tekrarlanır")
	void stopsAtRed() {
		orderBreaksCash = true;
		plan("FR-TRD-08").calls(BUY, BUY).says("Hata yok, her şey doğru");
		Exploration exploration = explore(30, llm);
		GoalResult first = exploration.goals().getFirst();
		assertEquals(End.RED, first.end());
		assertEquals(1, first.steps().size());
		assertTrue(first.isRed());
		assertEquals("INV-01", first.findings().getFirst().rule());
		assertTrue(first.findings().stream().allMatch(each -> "tekrarlandı".equals(each.repeat())), first.toString());
		assertEquals(3, exploration.goals().size(), "Sonraki hedefler temiz dünyada denenir");
	}

	@Test
	@DisplayName("NFR-CI-06 tekrarlanmayan hata da RED kalır")
	void keepsUnrepeatedRed() {
		orderBreaksCash = true;
		breaksLeft = 1;
		plan("FR-TRD-08").calls(BUY);
		Finding finding = explore(30, llm).findings().getFirst();
		assertTrue(finding.isRed());
		assertEquals("tekrarlanamadı", finding.repeat());
	}

	@Test
	@DisplayName("NFR-CI-06 tekrar denemesi yarıda kalsa da bulunan hata kaybolmaz")
	void keepsRedWhenRepeatFails() {
		orderBreaksCash = true;
		appDiesAfterRegistrations = 2;
		plan("FR-TRD-08").calls(BUY);
		assertThrows(AgentException.class, () -> explore(30, llm), "Sonraki hedefte uygulama hâlâ cevap vermiyor");
		GoalResult first = heard.getFirst();
		assertEquals("INV-01", first.findings().getFirst().rule());
		assertTrue(first.findings().getFirst().repeat().startsWith("tekrar denenemedi: "), first.toString());
	}

	@Test
	@DisplayName("NFR-CI-06 logdaki işaret sonucu gösterir: ✗ hata, ? şüphe, ✓ temiz")
	void marksResults() {
		plan("FR-TRD-08").calls(BUY, SUSPECT);
		List<GoalResult> goals = explore(30, llm).goals();
		assertTrue(goals.get(0).toString().startsWith("? FR-TRD-08") && !goals.get(0).isRed(), goals.get(0).toString());
		assertTrue(goals.get(1).toString().startsWith("✓ "), goals.get(1).toString());
		assertTrue(goals.get(1).toString().endsWith("Ajanın yorumu: bitti"), goals.get(1).toString());
		orderBreaksCash = true;
		plan("FR-TRD-08").calls(BUY);
		String red = explore(30, llm).goals().getFirst().toString();
		assertTrue(red.startsWith("✗ FR-TRD-08") && red.contains("[hata bulundu, 1 adım, 1 istek, "), red);
	}

	@Test
	@DisplayName("NFR-CI-07 model bir isteği cevaplayamazsa sadece o hedef biter, keşif sürer")
	void continuesAfterFailedRequest() {
		plan("FR-TRD-08").calls(BUY, SUSPECT).breaksJson();
		List<GoalResult> goals = explore(30, llm).goals();
		assertEquals(GoalResult.End.REQUEST_FAILED, goals.getFirst().end());
		assertEquals(1, goals.getFirst().findings().size());
		assertEquals(GoalResult.End.DONE, goals.get(1).end());
	}

	@Test
	@DisplayName("NFR-CI-06 LLM'in \"hata var\" demesi sadece sarı bulgudur")
	void suspicionIsYellow() {
		plan("FR-TRD-08").calls(BUY, SUSPECT).says("Hata buldum");
		Exploration exploration = explore(30, llm);
		assertEquals(List.of(Type.YELLOW), exploration.findings().stream().map(Finding::type).toList());
		assertEquals(End.DONE, exploration.goals().getFirst().end());
	}

	@Test
	@DisplayName("NFR-CI-07 model düşünce yarım hedef yedek modelle baştan başlar, bildirilmiş şüphe kaybolmaz")
	void restartsWithBackup() {
		ScriptedLlm backup = new ScriptedLlm().calls(BUY).says("erken").says("yedek bitirdi");
		plan("FR-TRD-08").calls(BUY, SUSPECT).goesDown();
		GoalResult first = explore(30, llm, backup).goals().getFirst();
		assertEquals("yedek bitirdi", first.conclusion());
		assertEquals(1, first.steps().size(), "Yarım konuşmanın adımları sayılmaz");
		assertEquals(2, backup.questions().getFirst().size(), "Yeni konuşma: yönerge ve hedef");
		assertEquals(1, first.findings().size());
	}

	@Test
	@DisplayName("NFR-CI-07 iki model de düşünce keşif durur, o ana kadarki sonuçlar ve denenmeyen hedefler bildirilir")
	void reportsUnavailable() {
		plan("FR-TRD-08").calls(BUY, SUSPECT).goesDown();
		Exploration exploration = explore(30, llm);
		assertTrue(exploration.unavailable().contains("404"), exploration.unavailable());
		assertEquals(End.LLM_UNAVAILABLE, exploration.goals().getFirst().end());
		assertEquals(1, exploration.findings().size());
		assertEquals(2, exploration.untried().size());
	}

	@Test
	@DisplayName("AC-13.8 / NFR-CI-07 istek sınırı dolunca keşif normal biter, yarım hedefin adımları kaybolmaz")
	void reportsLimit() {
		plan("FR-TRD-08").calls(BUY).calls(BUY);
		Exploration exploration = explore(3, llm);
		assertEquals("LLM istek sınırı doldu: 3", exploration.stopped());
		assertNull(exploration.unavailable());
		assertEquals(End.LLM_LIMIT, exploration.goals().getFirst().end());
		assertEquals(2, exploration.goals().getFirst().steps().size());
		assertEquals(2, exploration.untried().size());
	}

	private ScriptedLlm plan(String requirement) {
		return llm.calls(call("propose_goals",
				Map.of("goals", List.of(Map.of("requirement", requirement, "risk", "dene " + requirement)))));
	}

	private Exploration explore(int maxCalls, ScriptedLlm... models) {
		LlmGateway gateway = ScriptedLlm.gateway(maxCalls, models);
		GoalPlanner planner = new GoalPlanner(requirements, TestCatalog.read(testsDir), ChangedCode.none("yok"));
		return new AgentLoop(server.url(), "sifre", requirements, gateway).run(planner, heard::add);
	}
}
