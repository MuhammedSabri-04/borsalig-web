// P-13.1 – Temiz başlangıcın testleri
package com.muhammedsabri.agent.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.FakeServer;

class WorldTest {

	@Test
	@DisplayName("NFR-TST-01 / NFR-TST-02 önce saat 21 Aralık 10:00'a alınır, sonra sadece değişmiş fiyat düzeltilir")
	void resetsClockAndPrices() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			World.start(server.url(), "sifre", 0);

			assertEquals(List.of("/api/v1/auth/login", "/api/test/clock?now=2026-12-21T10:00:00",
					"/api/v1/instruments?size=100", "/api/test/prices/BTC?price=95000"),
					server.calls().stream().map(FakeServer.Call::path).toList());
		}
	}

	@Test
	@DisplayName("NFR-TST-01 listede olmayan varlık varsa ajan durur ve hangi sembolün eksik olduğunu söyler")
	void stopsOnUnknownInstrument() throws Exception {
		FakeBorsalig borsalig = new FakeBorsalig();
		borsalig.prices.put("YENI", "1.0000");
		try (FakeServer server = new FakeServer(borsalig)) {
			AgentException e = assertThrows(AgentException.class, () -> World.start(server.url(), "sifre", 0));
			assertTrue(e.getMessage().contains("YENI"));
		}
	}

	@Test
	@DisplayName("NFR-TST-06 istenen sayıda yatırımcı yeni e-postalarla kaydolur, hazırlık denemenin adımı sayılmaz")
	void registersInvestors() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			World first = World.start(server.url(), "sifre", 2);
			World second = World.start(server.url(), "sifre", 2);

			assertEquals(List.of("yatirimci1", "yatirimci2"), first.investors().stream().map(World.Investor::name).toList());
			assertEquals(11, first.investors().getFirst().userId());
			assertEquals(21, first.investors().getFirst().portfolioId());
			assertNotEquals(first.investors().getFirst().email(), second.investors().getFirst().email());
			assertEquals(List.of(), first.steps());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 hazırlık isteği başarısız olursa ajan durur ve hangi istek olduğunu söyler")
	void stopsWhenSetupFails() throws Exception {
		try (FakeServer server = new FakeServer(call -> FakeServer.error(404, "1001"))) {
			AgentException e = assertThrows(AgentException.class, () -> World.start(server.url(), "sifre", 0));
			assertTrue(e.getMessage().contains("/api/test/clock"));
		}
	}
}
