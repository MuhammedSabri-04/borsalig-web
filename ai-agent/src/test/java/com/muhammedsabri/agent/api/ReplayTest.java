// P-13.1 – Adımları yeniden çalıştırmanın testleri
package com.muhammedsabri.agent.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.api.World.Investor;

class ReplayTest {

	@Test
	@DisplayName("NFR-CI-06 adımlar aynı sırayla, yeni kullanıcı ve kayıt numaralarıyla yeniden çalışır")
	void replaysWithNewIds() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			World first = World.start(server.url(), "sifre", 2);
			Investor ali = first.investors().get(0);
			Investor veli = first.investors().get(1);
			// Çakışma: Ali'nin portföyü de ilk emir de 21 numaradır.
			long order = first.client().send(ali.name(), "POST", "/api/v1/orders",
					Map.of("portfolioId", ali.portfolioId(), "instrumentId", 5, "quantity", 3)).data().path("id").asLong();
			assertEquals(ali.portfolioId(), order);
			first.client().send(ali.name(), "POST", "/api/v1/orders/" + order + "/cancel", null);
			first.client().send(veli.name(), "GET", "/api/v1/portfolios/" + ali.portfolioId() + "/trades?page=0", null);
			first.client().send(veli.name(), "GET", "/api/v1/orders?portfolioId=" + veli.portfolioId() + "&size=21", null);
			first.client().send(ali.name(), "DELETE", "/api/v1/leagues/99/members/" + veli.userId(), null);
			first.client().send(ali.name(), "POST", "/api/v1/orders", "{\"quantity\": ");

			World second = World.start(server.url(), "sifre", 2);
			List<Step> again = Replay.run(first, second);

			// İkinci dünyada kullanıcılar 13 ve 14, portföyler 23 ve 24, ilk emir 41 (31'i bozuk emir almıştı).
			assertEquals(List.of(
					"yatirimci1 POST /api/v1/orders",
					"yatirimci1 POST /api/v1/orders/41/cancel",
					"yatirimci2 GET /api/v1/portfolios/23/trades?page=0",
					"yatirimci2 GET /api/v1/orders?portfolioId=24&size=21",
					"yatirimci1 DELETE /api/v1/leagues/99/members/14",
					"yatirimci1 POST /api/v1/orders"),
					again.stream().map(step -> step.request().toString()).toList());
			assertEquals(Json.parse("{\"portfolioId\":23,\"instrumentId\":5,\"quantity\":3}"),
					Json.parse(again.getFirst().body()));
			assertEquals("{\"quantity\": ", again.getLast().body());
		}
	}

	@Test
	@DisplayName("NFR-CI-06 davet kodu ve e-posta da yeni değeriyle gider")
	void replaysTexts() throws Exception {
		int[] leagues = { 0 };
		FakeBorsalig borsalig = new FakeBorsalig();
		try (FakeServer server = new FakeServer(call -> call.path().equals("/api/v1/leagues")
				? FakeServer.ok("{\"id\":" + ++leagues[0] + ",\"inviteCode\":\"KOD" + leagues[0] + "\"}")
				: borsalig.apply(call))) {
			World first = World.start(server.url(), "sifre", 1);
			first.client().send("yatirimci1", "POST", "/api/v1/leagues", Map.of("name", "Lig"));
			first.client().send("yatirimci1", "POST", "/api/v1/leagues/join", Map.of("inviteCode", "KOD1"));
			first.client().send(World.ADMIN, "POST", "/api/v1/admin/users",
					Map.of("email", first.investors().getFirst().email()));

			World second = World.start(server.url(), "sifre", 1);
			List<Step> again = Replay.run(first, second);

			assertEquals("{\"inviteCode\":\"KOD2\"}", again.get(1).body());
			assertEquals("{\"email\":\"" + second.investors().getFirst().email() + "\"}", again.get(2).body());
		}
	}

	@Test
	@DisplayName("INV-02 / NFR-CI-06 aynı anda atılan istekler tekrarda da aynı anda atılır, her gruptan sonra denetim çalışır")
	void replaysTogether() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			World first = World.start(server.url(), "sifre", 1);
			Request order = first.orderRequest(first.investors().getFirst(), 21, "BUY", "THYAO", 1);
			first.client().send(order);
			first.client().sendTogether(List.of(order, order, order));
			first.client().sendTogether(List.of(order, order));
			first.client().send(order);

			World second = World.start(server.url(), "sifre", 1);
			List<Integer> stepsAtAudit = new ArrayList<>();
			List<Step> again = Replay.run(first, second, () -> stepsAtAudit.add(second.steps().size()));

			assertEquals(Arrays.asList(null, 1, 1, 1, 2, 2, null), again.stream().map(Step::together).toList());
			assertEquals(List.of(1, 4, 6, 7), stepsAtAudit);
		}
	}

	@Test
	@DisplayName("NFR-CI-06 yatırımcı sayısı farklı dünyada yeniden çalıştırma reddedilir")
	void rejectsDifferentWorld() throws Exception {
		try (FakeServer server = new FakeServer(new FakeBorsalig())) {
			World one = World.start(server.url(), "sifre", 1);
			World two = World.start(server.url(), "sifre", 2);
			assertThrows(IllegalArgumentException.class, () -> Replay.run(one, two));
		}
	}
}
