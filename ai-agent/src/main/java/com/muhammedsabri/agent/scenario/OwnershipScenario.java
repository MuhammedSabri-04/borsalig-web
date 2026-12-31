// P-13.3 – Sabit senaryo 8, P-9.7 – bildirim silme
package com.muhammedsabri.agent.scenario;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.World.Investor;

public class OwnershipScenario implements FixedScenario {

	@Override
	public String name() {
		return "Başkasının verisi";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-07", "FR-TRD-16", "FR-PRT-06", "FR-WCH-07", "FR-ALR-08", "FR-NTF-02", "FR-NTF-07");
	}

	@Override
	public int investors() {
		return 2;
	}

	@Override
	public void play(Stage stage) {
		Investor ali = stage.investor(1);
		Investor veli = stage.investor(2);

		// Ali'nin her türden kaydı olur: işlem, bekleyen emir, izleme listesi, alarm, bildirim.
		stage.setPrice("THYAO", "100");
		stage.order("FR-TRD-02", 200, ali, ali.portfolioId(), "BUY", "THYAO", 10);
		long watchlist = create(stage, ali, "FR-WCH-01", "/api/v1/watchlists", Map.of("name", "Ali'nin listesi"));
		stage.act("FR-WCH-05", 200, ali.name(), "POST", "/api/v1/watchlists/" + watchlist + "/items",
				Map.of("instrumentId", stage.world().instrumentId("THYAO")));
		long alert = create(stage, ali, "FR-ALR-01", "/api/v1/alerts",
				Map.of("instrumentId", stage.world().instrumentId("THYAO"), "condition", "ABOVE", "targetPrice", 500));
		create(stage, ali, "FR-ALR-01", "/api/v1/alerts",
				Map.of("instrumentId", stage.world().instrumentId("GARAN"), "condition", "ABOVE", "targetPrice", 131));
		stage.setPrice("GARAN", "131");
		JsonNode notifications = read(stage, ali, "/api/v1/notifications").path("content");
		stage.expect(notifications.size() == 1, "FR-ALR-03", "Alarm tetiklenince Ali'nin bir bildirimi olur",
				notifications.size() + " bildirim");
		long notification = notifications.path(0).path("id").asLong();
		stage.setClock("2026-12-21T20:00:00");
		long pending = stage.order("FR-TRD-10", 200, ali, ali.portfolioId(), "BUY", "THYAO", 1).path("id").asLong();

		Map<String, JsonNode> before = recordsOf(stage, ali);

		String portfolio = "/api/v1/portfolios/" + ali.portfolioId();
		String list = "/api/v1/watchlists/" + watchlist;
		forbidden(stage, veli, "FR-PRT-06", "GET", portfolio, null);
		forbidden(stage, veli, "FR-PRT-06", "GET", portfolio + "/trades", null);
		forbidden(stage, veli, "FR-PRT-06", "GET", "/api/v1/orders?portfolioId=" + ali.portfolioId(), null);
		Request order = stage.orderRequest(veli, ali.portfolioId(), "SELL", "THYAO", 1);
		forbidden(stage, veli, "FR-TRD-16", order.method(), order.path(), order.body());
		forbidden(stage, veli, "FR-TRD-22", "POST", "/api/v1/orders/" + pending + "/cancel", null);
		forbidden(stage, veli, "FR-WCH-07", "PUT", list, Map.of("name", "Veli'nin adı"));
		forbidden(stage, veli, "FR-WCH-07", "POST", list + "/items",
				Map.of("instrumentId", stage.world().instrumentId("GARAN")));
		forbidden(stage, veli, "FR-WCH-07", "DELETE", list + "/items/" + stage.world().instrumentId("THYAO"), null);
		forbidden(stage, veli, "FR-WCH-07", "DELETE", list, null);
		forbidden(stage, veli, "FR-ALR-08", "DELETE", "/api/v1/alerts/" + alert, null);
		forbidden(stage, veli, "FR-NTF-02", "PUT", "/api/v1/notifications/" + notification + "/read", null);
		forbidden(stage, veli, "FR-NTF-07", "DELETE", "/api/v1/notifications/" + notification, null);
		// Kendi bildirimlerini okundu yapması Ali'ninkileri etkilemez.
		stage.probe("FR-NTF-03", 200, veli.name(), "PUT", "/api/v1/notifications/read-all", null);

		recordsOf(stage, ali).forEach((path, now) -> stage.note(now.equals(before.get(path)), "INV-07",
				"Veli'nin isteklerinden sonra Ali'nin " + path + " cevabı aynı kalır: " + before.get(path), now.toString()));
		// Veli hiçbir şey oluşturmadı: kendi portföyü dışında listelerinin hepsi boş olmalı.
		recordsOf(stage, veli).forEach((path, now) -> {
			if (!path.startsWith("/api/v1/portfolios/" + veli.portfolioId()) || path.endsWith("/trades")) {
				JsonNode rows = now.isArray() ? now : now.path("content");
				stage.note(rows.isArray() && rows.isEmpty(), "INV-07", "Veli'nin " + path + " listesi boş", now.toString());
			}
		});
		JsonNode portfolios = read(stage, veli, "/api/v1/portfolios");
		stage.note(portfolios.size() == 1 && portfolios.path(0).path("id").asLong() == veli.portfolioId(), "INV-07",
				"Veli'nin listesinde sadece kendi portföyü var", portfolios.toString());
		stage.audit();
	}

	private static long create(Stage stage, Investor investor, String rule, String path, Object body) {
		return stage.act(rule, 200, investor.name(), "POST", path, body).data().path("id").asLong();
	}

	// Her deneme hem kendi gereksinimiyle hem INV-07 ile ilgilidir; raporda gereksinim numarası yazar.
	private static void forbidden(Stage stage, Investor investor, String rule, String method, String path, Object body) {
		stage.probe("INV-07 / " + rule, 403, investor.name(), method, path, body);
	}

	private static Map<String, JsonNode> recordsOf(Stage stage, Investor investor) {
		String portfolio = "/api/v1/portfolios/" + investor.portfolioId();
		Map<String, JsonNode> records = new LinkedHashMap<>();
		for (String path : List.of(portfolio, portfolio + "/trades", "/api/v1/orders?portfolioId=" + investor.portfolioId(),
				"/api/v1/watchlists", "/api/v1/alerts", "/api/v1/notifications")) {
			records.put(path, read(stage, investor, path));
		}
		return records;
	}

	private static JsonNode read(Stage stage, Investor investor, String path) {
		return stage.probe("INV-07", 200, investor.name(), "GET", path, null).data();
	}
}
