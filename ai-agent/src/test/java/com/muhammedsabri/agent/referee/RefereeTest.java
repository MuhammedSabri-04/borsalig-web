// P-13.2 – Hakemin testleri: sağlam durumda sessiz, bozuk durumda tam olarak o kural
package com.muhammedsabri.agent.referee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;

class RefereeTest {

	private Referee referee;

	@BeforeEach
	void createReferee() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			referee = new Referee(World.start(server.url(), "sifre", 0));
		}
	}

	@Test
	@DisplayName("INV-01 … INV-06 / NFR-API-07 sağlam durumda, küsuratlı fiyatta da yanlış alarm çıkmaz")
	void acceptsHealthyState() {
		assertEquals(List.of(), judge(new Fixture()));
		// Aynı durum ikinci kez denetlenince de sessiz kalır.
		assertEquals(List.of(), judge(new Fixture()));
	}

	@Test
	@DisplayName("NFR-API-07 2.0 ile 2.00 eşit sayılır")
	void ignoresTrailingZeros() {
		assertEquals(List.of(), judge(new Fixture().set("/portfolios/0/detail/reservedCash", "501")
				.set("/portfolios/0/detail/totalValue", "100096.9200")));
	}

	// p = /portfolios/0/detail
	@ParameterizedTest(name = "{0} {1}")
	@DisplayName("INV-01 INV-02 INV-03 bozuk portföyde tam olarak o kural bulunur:")
	@CsvSource(delimiter = '|', value = {
			"INV-01 | nakdi ve kullanılabilir nakdi ≥ 0 | p/startingBalance=600; p/cashBalance=-63.08; p/reservedCash=0; p/availableCash=-63.08; p/totalValue=696.92; /portfolios/0/pending/0/reservedAmount=0",
			"INV-01 | nakit − bloke | p/availableCash=99336.92",
			"INV-01 | bekleyen alımların toplamı | p/reservedCash=500.00; p/availableCash=98836.92",
			"INV-01 | başlangıç − alımlar + satışlar − komisyon | p/cashBalance=99338.92; p/availableCash=98837.92; p/totalValue=100098.92",
			"INV-01 | 0 ≤ bloke ≤ nakit | p/startingBalance=1000; p/cashBalance=336.92; p/availableCash=-164.08; p/totalValue=1096.92",
			"INV-02 | adedi ≥ 1 | p/holdings/1/quantity=0; p/holdings/1/marketValue=0; p/holdingsValue=660; p/totalValue=99996.92",
			"INV-02 | 0 ≤ bloke adet ≤ adet | p/holdings/0/reservedQuantity=7; /portfolios/0/pending/1/quantity=7",
			"INV-02 | bekleyen satışların toplamı | p/holdings/0/reservedQuantity=1",
			"INV-02 | THYAO adedi (alımlar − satışlar) = 6 | p/holdings/0/quantity=10; p/holdings/0/marketValue=1100; p/holdingsValue=1200; p/totalValue=100536.92",
			"INV-02 | GARAN adedi (alımlar − satışlar) = 3 | p/holdings=[]; p/holdingsValue=0; p/totalValue=99336.92; /portfolios/0/pending/1/quantity=0",
			"INV-03 | fiyatı (varlık listesindeki) = 110 | p/holdings/0/currentPrice=100; p/holdings/0/marketValue=600; p/holdingsValue=700; p/totalValue=100036.92",
			"INV-03 | değeri (adet × fiyat) = 660 | p/holdings/0/marketValue=661; p/holdingsValue=761; p/totalValue=100097.92",
			"INV-03 | hisselerinin değeri = 760 | p/holdingsValue=660; p/totalValue=99996.92",
			"INV-03 | toplam değeri (nakit + hisseler) = 100096.92 | p/totalValue=99595.92",
			"INV-03 | yatirimci2 lig 5 sıralamasında toplamı (portföydeki) = 50000 | /league/ranking/1/totalValue=49999.99" })
	void findsBrokenPortfolio(String rule, String expected, String changes) {
		List<Finding> findings = judge(new Fixture().setAll(changes.replace("p/", "/portfolios/0/detail/")));
		assertOnly(rule, findings);
		// Aynı kuralın başka bir maddesi değil, aranan maddesi bulmuş olmalı.
		assertTrue(findings.stream().anyMatch(finding -> finding.expected().contains(expected)), findings::toString);
	}

	@Test
	@DisplayName("INV-01 / INV-02 sınırda durmak hata değildir: nakdin tamamı ve hissenin tamamı bloke")
	void acceptsBoundaries() {
		// Kullanılabilir nakit 0,00: bekleyen alım nakdin tamamını, bekleyen satış 6 THYAO'nun hepsini bloke ediyor.
		assertEquals(List.of(), judge(new Fixture().setAll("/portfolios/0/detail/reservedCash=99336.92;"
				+ "/portfolios/0/detail/availableCash=0.00; /portfolios/0/pending/0/reservedAmount=99336.92;"
				+ "/portfolios/0/detail/holdings/0/reservedQuantity=6; /portfolios/0/pending/1/quantity=6")));
		// Nakit 0,00: başlangıç bakiyesinin tamamı harcanmış (1.002,00 + 100,20 − 439,12 = 663,08).
		assertEquals(List.of(), judge(new Fixture().setAll("/portfolios/0/detail/startingBalance=663.08;"
				+ "/portfolios/0/detail/cashBalance=0.00; /portfolios/0/detail/reservedCash=0.00;"
				+ "/portfolios/0/detail/availableCash=0.00; /portfolios/0/detail/totalValue=760.00;"
				+ "/portfolios/0/pending/0/reservedAmount=0.00")));
	}

	@Test
	@DisplayName("INV-03 pozisyondaki varlık, varlık listesinde yoksa bulunur")
	void findsUnknownInstrument() {
		List<Finding> findings = judge(new Fixture().set("/portfolios/0/detail/holdings/1/instrumentId", "77"));
		assertOnly("INV-03", findings);
		assertEquals("yatirimci1 portföy 8 GARAN varlık listesinde var", findings.getFirst().expected());
	}

	@ParameterizedTest(name = "{0} {1}")
	@DisplayName("INV-04 INV-05 bozuk ligde tam olarak o kural bulunur:")
	@CsvSource(delimiter = '|', value = {
			"INV-04 | üye az bakiyeyle başlamış | /portfolios/2/detail/startingBalance=49500; /portfolios/2/detail/cashBalance=49500; /portfolios/2/detail/availableCash=49500; /portfolios/2/detail/totalValue=49500; /league/ranking/1/totalValue=49500",
			"INV-04 | başlamamış ligde toplam farklı | /league/detail/status=\"PENDING\"",
			"INV-05 | sıra numarası atlanmış | /league/ranking/2/rank=4",
			"INV-05 | küçük toplam üstte | /league/ranking/2/totalValue=50000.01",
			"INV-05 | eşitlikte sonra katılan üstte | /league/ranking/0/joinedAt=\"2026-12-21T10:02:00\"",
			"INV-05 | ayrılan üye hâlâ sıralamada | /portfolios/2/left=true" })
	void findsBrokenLeague(String rule, String situation, String changes) {
		assertOnly(rule, judge(new Fixture().setAll(changes)));
	}

	@Test
	@DisplayName("INV-05 aynı anda katılan iki üyenin eşitliği hata değildir (ajanın saati sabittir)")
	void acceptsSameJoinTime() {
		assertEquals(List.of(), judge(new Fixture().set("/league/ranking/1/joinedAt", "\"2026-12-21T10:00:00\"")));
	}

	@Test
	@DisplayName("INV-05 üye sıralamada yoksa bulunur, ayrılmışsa olmaması doğrudur")
	void findsMissingMember() {
		assertOnly("INV-05", judge(new Fixture().remove("/league/ranking", 1).set("/league/ranking/1/rank", "2")));
		assertEquals(List.of(), judge(new Fixture().remove("/league/ranking", 1).set("/league/ranking/1/rank", "2")
				.set("/portfolios/2/left", "true")));
	}

	@Test
	@DisplayName("INV-04 başlamış lige yeni üye girerse bulunur, başlamadan girmesi ve ayrılma doğrudur")
	void findsLateJoin() {
		String fourth = "{\"userId\": 4}";
		judge(new Fixture());
		assertOnly("INV-04", judge(new Fixture().add("/league/detail/members", fourth)));

		judge(new Fixture().set("/league/detail/status", "\"PENDING\"").set("/league/ranking/2/totalValue", "50000")
				.set("/league/ranking/2/joinedAt", "\"2026-12-21T10:05:00\""));
		assertEquals(List.of(), judge(new Fixture().add("/league/detail/members", fourth)));
		assertEquals(List.of(), judge(new Fixture().remove("/league/detail/members", 2)));
	}

	@ParameterizedTest(name = "{0} → {1}")
	@DisplayName("INV-06 işlem sadece piyasa açıkken yapılır (BIST 10:00–18:00, hafta içi):")
	@CsvSource({ "2026-12-21T10:00:00, true", "2026-12-21T09:59:59, false", "2026-12-21T17:59:59, true",
			"2026-12-21T18:00:00, false", "2026-12-26T12:00:00, false", "2026-12-27T12:00:00, false" })
	void checksMarketHours(String executedAt, boolean open) {
		List<Finding> findings = judge(new Fixture().set("/portfolios/0/trades/0/executedAt", '"' + executedAt + '"'));
		if (open) {
			assertEquals(List.of(), findings);
		} else {
			assertOnly("INV-06", findings);
		}
	}

	@Test
	@DisplayName("INV-06 / FR-SIM-01 açılışı kapanışına eşit piyasa gün boyu, hafta sonu açık olan her gün açıktır")
	void knowsAlwaysOpenMarket() {
		String hours = "{\"openTime\": \"00:00:00\", \"closeTime\": \"00:00:00\", \"weekendOpen\": %s}";
		LocalDateTime sunday = LocalDateTime.of(2026, 12, 27, 3, 0);
		assertTrue(TradingRules.isOpen(Fixture.read(hours.formatted(true)), sunday));
		assertEquals(false, TradingRules.isOpen(Fixture.read(hours.formatted(false)), sunday));
		assertTrue(TradingRules.isOpen(Fixture.read(hours.formatted(false)), sunday.plusDays(1)));
	}

	@Test
	@DisplayName("INV-06 piyasa saatleri sonradan değişince eski işlemler yanlış alarm vermez")
	void forgivesOldTrades() {
		judge(new Fixture());
		assertEquals(List.of(), judge(new Fixture().set("/markets/0/openTime", "\"13:00:00\"")));
	}

	@Test
	@DisplayName("INV-06 bitiş zamanından sonraki lig işlemi bulunur")
	void findsTradeAfterLeagueEnd() {
		assertOnly("INV-06", judge(leagueTrade("2026-12-24T10:00:00")));
		assertEquals(List.of(), judge(leagueTrade("2026-12-23T17:59:59")));
	}

	@Test
	@DisplayName("INV-06 lig bitirildikten sonra bekleyen emir ve yeni işlem bulunur; süresi dolmuş ama bitirilmemiş ligde emir bekleyebilir")
	void checksSettledLeague() {
		Step finish = step("POST", "/api/test/leagues/5/finish", 200, "null");
		Fixture waiting = new Fixture().set("/league/detail/status", "\"FINISHED\"")
				.add("/portfolios/1/pending", "{\"symbol\": \"ASELS\", \"side\": \"BUY\", \"quantity\": 1, \"reservedAmount\": 0}");
		assertEquals(List.of(), judge(waiting));
		assertOnly("INV-06", judge(waiting, finish));

		Fixture finished = new Fixture().set("/league/detail/status", "\"FINISHED\"");
		assertEquals(List.of(), judge(finished));
		// Biten ligin sıralaması yeni işlemden etkilenmez, 50.000,00 kalır.
		assertOnly("INV-06", judge(leagueTrade("2026-12-23T12:00:00").set("/league/detail/status", "\"FINISHED\"")
				.set("/league/ranking/1/totalValue", "50000")));
	}

	@Test
	@DisplayName("INV-06 biten ligin portföyüyle kabul edilen emir bulunur, bitmeden hemen önce verilen doğrudur")
	void findsOrderInFinishedLeague() {
		Step order = step("POST", "/api/v1/orders", 200, "{\"portfolioId\": 9, \"status\": \"PENDING\"}");
		Step rejected = step("POST", "/api/v1/orders", 422, "null");
		Fixture finished = new Fixture().set("/league/detail/status", "\"FINISHED\"");
		judge(new Fixture());
		assertEquals(List.of(), judge(finished, order));
		assertEquals(List.of(), judge(finished, rejected));
		assertOnly("INV-06", judge(finished, order));
	}

	@Test
	@DisplayName("INV-06 bekleyenler işletildikten sonra açık piyasada PENDING emir kalırsa bulunur")
	void findsForgottenOrder() {
		Step process = step("POST", "/api/test/orders/process-pending", 200, "null");
		Step clock = step("POST", "/api/test/clock?now=2026-12-22T10:00:00", 200, "null");
		Fixture open = new Fixture().set("/markets/0/open", "true");
		assertEquals(List.of(), judge(new Fixture(), process));
		assertEquals(List.of(), judge(open, process, clock));
		assertOnly("INV-06", judge(open, clock, process));
		// Araya giren okuma kuralı kapatmaz.
		assertOnly("INV-06", judge(open, process, step("GET", "/api/v1/orders", 200, "null")));
	}

	@Test
	@DisplayName("INV-06 / FR-TRD-24 süresi dolmuş ligin emri işletmede atlanır, bitirilince iptal edilir: PENDING kalması doğrudur")
	void acceptsWaitingOrderOfExpiredLeague() {
		Fixture expired = new Fixture().set("/markets/0/open", "true").set("/portfolios/0/pending", "[]")
				.setAll("/portfolios/0/detail/reservedCash=0; /portfolios/0/detail/availableCash=99336.92;"
						+ "/portfolios/0/detail/holdings/0/reservedQuantity=0; /league/detail/status=\"FINISHED\"")
				.add("/portfolios/1/pending",
						"{\"instrumentId\": 3, \"symbol\": \"ASELS\", \"side\": \"BUY\", \"quantity\": 1, \"reservedAmount\": 0}");
		assertEquals(List.of(), judge(expired, step("POST", "/api/test/orders/process-pending", 200, "null")));
	}

	@Test
	@DisplayName("INV-06 biten lig varken kişisel portföyle verilen emir doğrudur")
	void acceptsPersonalOrderWhileLeagueIsFinished() {
		Fixture finished = new Fixture().set("/league/detail/status", "\"FINISHED\"");
		judge(finished);
		assertEquals(List.of(), judge(finished, step("POST", "/api/v1/orders", 200, "{\"portfolioId\": 8}")));
	}

	@Test
	@DisplayName("INV-05 / FR-LGE-13 süren ligin sıralaması değişebilir; lig bitmeden yapılmış işlemler bitişte hata sayılmaz")
	void acceptsRunningLeagueChanges() {
		judge(new Fixture());
		assertEquals(List.of(), judge(leagueTrade("2026-12-23T12:00:00")));
		assertEquals(List.of(), judge(leagueTrade("2026-12-23T12:00:00").set("/league/detail/status", "\"FINISHED\""),
				step("POST", "/api/test/leagues/5/finish", 200, "null")));
	}

	@Test
	@DisplayName("INV-05 / FR-LGE-16 biten ligin sıralaması sonradan değişirse bulunur")
	void findsChangedFinalRanking() {
		Fixture finished = new Fixture().set("/league/detail/status", "\"FINISHED\"");
		assertEquals(List.of(), judge(finished, step("POST", "/api/test/leagues/5/finish", 200, "null")));
		assertEquals(List.of(), judge(finished));
		// Portföyün değeri değişebilir, sıralama değişemez.
		assertOnly("INV-05", judge(finished.set("/league/ranking/2/totalValue", "48000")));
	}

	@Test
	@DisplayName("NFR-API-09 5xx dönen istek bulunur, 4xx bulunmaz")
	void findsServerError() {
		assertEquals(List.of(), judge(new Fixture(), step("POST", "/api/v1/orders", 422, "null")));
		List<Finding> findings = judge(new Fixture(), step("POST", "/api/v1/orders", 500, "null"));
		assertOnly("NFR-API-09", findings);
		assertTrue(findings.getFirst().expected().contains("ali POST /api/v1/orders"));
	}

	@Test
	@DisplayName("NFR-API-03 cevaptan kaybolan alan 0 sayılmaz, ajan durur")
	void stopsOnMissingField() {
		AgentException e = assertThrows(AgentException.class,
				() -> judge(new Fixture().set("/portfolios/0/detail/reservedCash", "null")));
		assertTrue(e.getMessage().contains("reservedCash"));
	}

	@Test
	@DisplayName("NFR-CI-06 LLM'in şüphesi (YELLOW) kesin hata sayılmaz")
	void yellowIsNotRed() {
		assertTrue(new Finding(Finding.Type.RED, "INV-01", "", "", "", null).isRed());
		assertEquals(false, new Finding(Finding.Type.YELLOW, "INV-01", "", "", "", null).isRed());
	}

	private static Fixture leagueTrade(String executedAt) {
		// 1 ASELS @100 + 0,20 komisyon: nakit 49.899,80, toplam 49.999,80.
		return new Fixture().add("/portfolios/2/trades",
				"{\"id\": 99, \"instrumentId\": 3, \"symbol\": \"ASELS\", \"side\": \"BUY\", \"quantity\": 1, \"price\": 100, "
						+ "\"commission\": 0.20, \"executedAt\": \"" + executedAt + "\"}")
				.setAll("/portfolios/2/detail/cashBalance=49899.80; /portfolios/2/detail/availableCash=49899.80;"
						+ "/portfolios/2/detail/holdingsValue=100; /portfolios/2/detail/totalValue=49999.80;"
						+ "/league/ranking/1/totalValue=49999.80")
				.set("/portfolios/2/detail/holdings",
						"[{\"instrumentId\": 3, \"symbol\": \"ASELS\", \"quantity\": 1, \"reservedQuantity\": 0, "
								+ "\"currentPrice\": 100, \"marketValue\": 100}]");
	}

	private static Step step(String method, String path, int status, String data) {
		return new Step(1, "ali", method, path, null, status, "", "2026-12-21T07:00:00Z", 1, null, Fixture.read("{\"data\": " + data + "}"),
				new Request("ali", method, path, null));
	}

	private List<Finding> judge(Fixture fixture, Step... steps) {
		return referee.judge(List.of(steps), fixture.snapshot(), "test");
	}

	private static void assertOnly(String rule, List<Finding> findings) {
		assertEquals(Set.of(rule), findings.stream().map(Finding::rule).collect(Collectors.toSet()), findings::toString);
	}
}
