// P-13.2 – Hakem testlerinin sağlam durumu
package com.muhammedsabri.agent.referee;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.World.Investor;
import com.muhammedsabri.agent.referee.Snapshot.LeagueView;
import com.muhammedsabri.agent.referee.Snapshot.PortfolioView;

// Elle hesap, Ali'nin kişisel portföyü (100.000,00 ile başlar):
//   10 THYAO @100       → 1.000,00 + komisyon 2,00  → nakit 98.998,00
//   3 GARAN @33,3333    → 99,9999 → 100,00 + 0,20   → nakit 98.897,80   (NFR-API-07'deki küsuratlı örnek)
//   4 THYAO satış @110  → 440,00 − 0,88             → nakit 99.336,92
//   Bekleyen: 5 ASELS alım (bloke 501,00), 2 THYAO satış. Kullanılabilir 98.835,92.
//   Hisseler: 6 THYAO @110 = 660,00 + 3 GARAN @33,3333 = 100,00 → 760,00. Toplam 100.096,92.
// Lig 5: 50.000,00 ile başlamış; Ali ve Veli işlem yapmamış, üçüncü üye 49.000,00'a düşmüş.
class Fixture {

	private static final String HEALTHY = """
			{
			 "instruments": [
			  {"id": 1, "symbol": "THYAO", "marketCode": "BIST", "currentPrice": 110.0000},
			  {"id": 2, "symbol": "GARAN", "marketCode": "BIST", "currentPrice": 33.3333},
			  {"id": 3, "symbol": "ASELS", "marketCode": "BIST", "currentPrice": 100.0000}],
			 "markets": [{"code": "BIST", "openTime": "10:00:00", "closeTime": "18:00:00", "weekendOpen": false, "open": false}],
			 "portfolios": [
			  {"user": 1, "id": 8, "leagueId": null, "left": false,
			   "detail": {"cashBalance": 99336.92, "reservedCash": 501.00, "availableCash": 98835.92, "holdingsValue": 760.00,
			    "totalValue": 100096.92, "startingBalance": 100000.00, "holdings": [
			     {"instrumentId": 1, "symbol": "THYAO", "quantity": 6, "reservedQuantity": 2, "currentPrice": 110.0000, "marketValue": 660.00},
			     {"instrumentId": 2, "symbol": "GARAN", "quantity": 3, "reservedQuantity": 0, "currentPrice": 33.3333, "marketValue": 100.00}]},
			   "pending": [
			    {"instrumentId": 3, "symbol": "ASELS", "side": "BUY", "quantity": 5, "reservedAmount": 501.00},
			    {"instrumentId": 1, "symbol": "THYAO", "side": "SELL", "quantity": 2, "reservedAmount": null}],
			   "trades": [
			    {"id": 1, "instrumentId": 1, "symbol": "THYAO", "side": "BUY", "quantity": 10, "price": 100.0000, "commission": 2.00, "executedAt": "2026-12-21T10:00:00"},
			    {"id": 2, "instrumentId": 2, "symbol": "GARAN", "side": "BUY", "quantity": 3, "price": 33.3333, "commission": 0.20, "executedAt": "2026-12-21T12:00:00"},
			    {"id": 3, "instrumentId": 1, "symbol": "THYAO", "side": "SELL", "quantity": 4, "price": 110.0000, "commission": 0.88, "executedAt": "2026-12-21T17:59:59"}]},
			  {"user": 1, "id": 9, "leagueId": 5, "left": false, "detail": {"cashBalance": 50000.00, "reservedCash": 0.00,
			    "availableCash": 50000.00, "holdingsValue": 0.00, "totalValue": 50000.00, "startingBalance": 50000.00, "holdings": []},
			   "pending": [], "trades": []},
			  {"user": 2, "id": 10, "leagueId": 5, "left": false, "detail": {"cashBalance": 50000.00, "reservedCash": 0.00,
			    "availableCash": 50000.00, "holdingsValue": 0.00, "totalValue": 50000.00, "startingBalance": 50000.00, "holdings": []},
			   "pending": [], "trades": []}],
			 "league": {
			  "detail": {"status": "ACTIVE", "startingBalance": 50000, "endAt": "2026-12-24T10:00:00", "members": [{"userId": 1}, {"userId": 2}, {"userId": 3}]},
			  "ranking": [
			   {"rank": 1, "userId": 1, "displayName": "Ali", "totalValue": 50000.00, "joinedAt": "2026-12-21T10:00:00"},
			   {"rank": 2, "userId": 2, "displayName": "Veli", "totalValue": 50000.00, "joinedAt": "2026-12-21T10:01:00"},
			   {"rank": 3, "userId": 3, "displayName": "Can", "totalValue": 49000.00, "joinedAt": "2026-12-21T09:00:00"}]}
			}
			""";

	private static final List<Investor> INVESTORS = List.of(new Investor("yatirimci1", "a@ajan.test", 1, 8),
			new Investor("yatirimci2", "b@ajan.test", 2, 7));

	private final JsonNode root = read(HEALTHY);

	// "/portfolios/0/detail/cashBalance" = "-5.00" gibi tek bir alanı değiştirir. Değer JSON'dır: "\"PENDING\"".
	Fixture set(String pointer, String json) {
		JsonPointer path = JsonPointer.compile(pointer);
		JsonNode parent = root.at(path.head());
		String last = path.last().getMatchingProperty();
		if (parent instanceof ArrayNode array) {
			array.set(Integer.parseInt(last), read(json));
		} else {
			((ObjectNode) parent).set(last, read(json));
		}
		return this;
	}

	Fixture setAll(String changes) {
		for (String change : changes.split(";")) {
			String[] parts = change.split("=", 2);
			set(parts[0].strip(), parts[1].strip());
		}
		return this;
	}

	Fixture add(String pointer, String json) {
		((ArrayNode) root.at(pointer)).add(read(json));
		return this;
	}

	Fixture remove(String pointer, int index) {
		((ArrayNode) root.at(pointer)).remove(index);
		return this;
	}

	Snapshot snapshot() {
		JsonNode copy = root.deepCopy();
		Map<Long, JsonNode> instruments = new HashMap<>();
		copy.path("instruments").forEach(node -> instruments.put(node.path("id").asLong(), node));
		Map<String, JsonNode> markets = new HashMap<>();
		copy.path("markets").forEach(node -> markets.put(node.path("code").asText(), node));
		List<PortfolioView> portfolios = new ArrayList<>();
		copy.path("portfolios").forEach(node -> portfolios.add(new PortfolioView(
				INVESTORS.get(node.path("user").asInt() - 1), node.path("id").asLong(),
				node.hasNonNull("leagueId") ? node.path("leagueId").asLong() : null, node.path("left").asBoolean(),
				node.path("detail"), list(node.path("pending")), list(node.path("trades")))));
		return new Snapshot(instruments, markets, portfolios,
				new TreeMap<>(Map.of(5L, new LeagueView(5, copy.at("/league/detail"), list(copy.at("/league/ranking"))))));
	}

	static JsonNode read(String json) {
		try {
			return Json.MAPPER.readTree(json);
		} catch (JsonProcessingException e) {
			throw new IllegalArgumentException(json, e);
		}
	}

	private static List<JsonNode> list(JsonNode array) {
		return array.valueStream().toList();
	}
}
