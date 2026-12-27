// P-13.1 – World'ün ihtiyacı kadar BorsaLig: kayıt, portföy, varlık listesi, emir, P-13.2 – hakemin okudukları
package com.muhammedsabri.agent.api;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.muhammedsabri.agent.FakeServer;
import com.muhammedsabri.agent.FakeServer.Call;
import com.muhammedsabri.agent.FakeServer.Reply;

// id'ler gerçek veritabanındaki gibi her kayıtta artar. İlk emrin numarası bilerek ilk portföyünkiyle aynıdır (21),
// ama ikinci denemede farklı artarlar: portföy 23, emir 41 olur.
public class FakeBorsalig implements Function<Call, Reply> {

	final Map<String, String> prices = new HashMap<>(Map.of("THYAO", "310.0000", "BTC", "94000.0000"));

	// Her portföyün detayında görünen nakit. Eksi verilirse INV-01 bozulur.
	public String cash = "100000.00";

	private long users = 10;
	private long orders = 11;

	@Override
	public Reply apply(Call call) {
		String path = call.path();
		if (path.equals("/api/v1/auth/register")) {
			users++;
			return FakeServer.ok("{\"token\":\"kayit-token\",\"user\":{\"id\":" + users + "}}");
		}
		if (path.equals("/api/v1/portfolios")) {
			return FakeServer.ok("[{\"id\":" + (users + 10) + ",\"leagueId\":null}]");
		}
		if (path.startsWith("/api/v1/portfolios/") && path.contains("/trades") || path.startsWith("/api/v1/orders?")) {
			return FakeServer.ok("{\"content\":[],\"totalPages\":0}");
		}
		if (path.startsWith("/api/v1/portfolios/")) {
			return FakeServer.ok("""
					{"cashBalance":%1$s,"reservedCash":0.00,"availableCash":%1$s,"holdingsValue":0.00,"totalValue":%1$s,
					"startingBalance":100000.00,"holdings":[]}""".formatted(cash));
		}
		if (path.equals("/api/v1/markets")) {
			return FakeServer.ok("[]");
		}
		if (path.startsWith("/api/v1/instruments")) {
			StringBuilder content = new StringBuilder();
			prices.forEach((symbol, price) -> content.append(content.isEmpty() ? "" : ",")
					.append("{\"symbol\":\"" + symbol + "\",\"currentPrice\":" + price + "}"));
			return FakeServer.ok("{\"content\":[" + content + "]}");
		}
		if (path.equals("/api/v1/orders")) {
			orders += 10;
			return FakeServer.ok("{\"id\":" + orders + ",\"portfolioId\":" + Json.parse(call.body()).path("portfolioId") + "}");
		}
		return FakeServer.ok("null");
	}
}
