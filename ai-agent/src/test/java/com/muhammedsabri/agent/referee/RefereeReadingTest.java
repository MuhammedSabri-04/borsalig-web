// P-13.2 – Hakemin API'yi okumasının testleri
package com.muhammedsabri.agent.referee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Reply;
import com.muhammedsabri.agent.api.FakeBorsalig;
import com.muhammedsabri.agent.api.World;

class RefereeReadingTest {

	private final FakeBorsalig borsalig = new FakeBorsalig();
	private String brokenPath = "yok";
	private Reply brokenReply;

	@Test
	@DisplayName("INV-01 hakemin okumaları denemenin adımlarına karışmaz ve yeni denetim başlatmaz")
	void keepsStepsClean() throws Exception {
		try (FakeServer server = server()) {
			World world = World.start(server.url(), "sifre", 1);
			world.client().send("yatirimci1", "GET", "/api/v1/users/me", null);

			assertEquals(List.of(), new Referee(world).audit());
			assertEquals(1, world.steps().size());
		}
	}

	@Test
	@DisplayName("INV-01 100'den fazla işlemde bütün sayfalar okunur")
	void readsAllPages() throws Exception {
		// 150 işlem, her biri 1,00 komisyonla 9,00'luk alım ve satımdır: 75 alım + 75 satım → nakit 150,00 azalır.
		borsalig.cash = "99850.00";
		try (FakeServer server = new FakeServer(call -> {
			if (!call.path().contains("/trades")) {
				return call.path().startsWith("/api/v1/instruments") ? FakeServer.ok(
						"{\"content\":[{\"id\":1,\"symbol\":\"BTC\",\"marketCode\":\"CRYPTO\",\"currentPrice\":95000}],\"totalPages\":1}")
						: call.path().equals("/api/v1/markets") ? FakeServer.ok(
								"[{\"code\":\"CRYPTO\",\"openTime\":\"00:00:00\",\"closeTime\":\"00:00:00\",\"weekendOpen\":true}]")
								: borsalig.apply(call);
			}
			boolean first = call.path().contains("page=0");
			return FakeServer.ok("{\"content\":[" + IntStream.range(first ? 0 : 100, first ? 100 : 150)
					.mapToObj(id -> "{\"id\":" + id + ",\"instrumentId\":1,\"symbol\":\"BTC\",\"side\":\""
							+ (id % 2 == 0 ? "BUY" : "SELL")
							+ "\",\"quantity\":1,\"price\":9,\"commission\":1.00,\"executedAt\":\"2026-12-21T10:00:00\"}")
					.collect(Collectors.joining(",")) + "],\"totalPages\":2}");
		})) {
			assertEquals(List.of(), new Referee(World.start(server.url(), "sifre", 1)).audit());
		}
	}

	@Test
	@DisplayName("NFR-API-09 denetim okuması 5xx dönerse kesin hatadır")
	void reportsServerErrorWhileReading() throws Exception {
		try (FakeServer server = server()) {
			World world = World.start(server.url(), "sifre", 1);
			brokenPath = "/trades";
			brokenReply = FakeServer.error(500, "9999");

			List<Finding> findings = new Referee(world).audit();

			assertEquals(List.of("NFR-API-09"), findings.stream().map(Finding::rule).toList());
			assertTrue(findings.getFirst().isRed());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 durum okunamazsa 'hata yok' denmez, ajan durur")
	void stopsWhenStateIsUnreadable() throws Exception {
		try (FakeServer server = server()) {
			World world = World.start(server.url(), "sifre", 1);
			brokenPath = "/trades";
			brokenReply = FakeServer.error(404, "1001");

			AgentException e = assertThrows(AgentException.class, () -> new Referee(world).audit());
			assertTrue(e.getMessage().contains("/trades"));
		}
	}

	@Test
	@DisplayName("NFR-API-09 adım 5xx aldıysa, sonrasında durum okunamasa da bulgu kaybolmaz")
	void keepsServerErrorWhenStateIsUnreadable() throws Exception {
		try (FakeServer server = server()) {
			World world = World.start(server.url(), "sifre", 1);
			brokenPath = "/api/v1/orders";
			brokenReply = FakeServer.error(500, "9999");
			world.client().send("yatirimci1", "POST", "/api/v1/orders", "{}");
			brokenReply = FakeServer.error(404, "1001");

			List<Finding> findings = new Referee(world).audit();

			assertEquals(List.of("yatirimci1 POST /api/v1/orders 5xx dönmez"), findings.stream().map(Finding::expected).toList());
		}
	}

	@Test
	@DisplayName("INV-01 rolü değiştirilen veya pasifleştirilen yatırımcı atlanır, ajan durmaz")
	void skipsClosedInvestor() throws Exception {
		try (FakeServer server = server()) {
			World world = World.start(server.url(), "sifre", 1);
			brokenPath = "/api/v1/portfolios";
			brokenReply = FakeServer.error(403, "1006");
			assertEquals(List.of(), new Referee(world).audit());
			brokenReply = FakeServer.error(401, "1007");
			assertEquals(List.of(), new Referee(world).audit());
			brokenReply = FakeServer.error(404, "1001");
			assertThrows(AgentException.class, () -> new Referee(world).audit());
		}
	}

	@Test
	@DisplayName("INV-04 / INV-05 lig portföyü olan yatırımcının ligi ve sıralaması da okunur")
	void readsLeague() throws Exception {
		String[] total = { "100000.00" };
		try (FakeServer server = new FakeServer(call -> switch (call.path()) {
			case "/api/v1/portfolios" -> FakeServer.ok("[{\"id\":1,\"leagueId\":5,\"leftAt\":null}]");
			case "/api/v1/leagues/5" -> FakeServer.ok("{\"status\":\"ACTIVE\",\"startingBalance\":100000,\"members\":[]}");
			case "/api/v1/leagues/5/ranking" -> FakeServer.ok("[{\"rank\":1,\"userId\":11,\"displayName\":\"Ali\","
					+ "\"totalValue\":" + total[0] + ",\"joinedAt\":\"2026-12-21T10:00:00\"}]");
			default -> borsalig.apply(call);
		})) {
			World world = World.start(server.url(), "sifre", 1);
			Referee referee = new Referee(world);
			assertEquals(List.of(), referee.audit());
			total[0] = "99999.00";
			assertEquals(List.of("INV-03"), referee.audit().stream().map(Finding::rule).toList());
		}
	}

	private FakeServer server() throws Exception {
		return new FakeServer(call -> call.path().contains(brokenPath) ? brokenReply : borsalig.apply(call));
	}
}
