// P-13.2 – Portföy kuralları: INV-01 nakit, INV-02 adet, INV-03 toplam değer
package com.muhammedsabri.agent.referee;

import static com.muhammedsabri.agent.referee.Snapshot.number;
import static com.muhammedsabri.agent.referee.Snapshot.sum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.referee.Snapshot.PortfolioView;

// Hesaplar requirements.md'deki "Denetim" maddelerinden yazıldı, uygulamanın kodundan kopyalanmadı: kopyalansaydı
// uygulamadaki hata burada da olur ve hiç görünmezdi.
final class PortfolioRules {

	private PortfolioRules() {
	}

	static void check(PortfolioView portfolio, Snapshot now, Findings findings) {
		List<JsonNode> holdings = List.copyOf(portfolio.detail().path("holdings").valueStream().toList());
		checkCash(portfolio, findings);
		checkQuantities(portfolio, holdings, findings);
		checkValues(portfolio, holdings, now, findings);
	}

	private static void checkCash(PortfolioView portfolio, Findings findings) {
		String name = portfolio.name();
		JsonNode detail = portfolio.detail();
		BigDecimal cash = number(detail, "cashBalance");
		BigDecimal reserved = number(detail, "reservedCash");
		BigDecimal available = number(detail, "availableCash");

		findings.require(cash.signum() >= 0 && available.signum() >= 0, "INV-01",
				name + " nakdi ve kullanılabilir nakdi ≥ 0", "nakit " + cash + ", kullanılabilir " + available);
		findings.require(reserved.signum() >= 0 && reserved.compareTo(cash) <= 0, "INV-01",
				name + " için 0 ≤ bloke ≤ nakit", "bloke " + reserved + ", nakit " + cash);
		findings.equal("INV-01", name + " kullanılabilir nakdi (nakit − bloke)", cash.subtract(reserved), available);
		findings.equal("INV-01", name + " bloke nakdi (bekleyen alımların toplamı)",
				sum(ofSide(portfolio.pending(), "BUY"), "reservedAmount"), reserved);

		BigDecimal expected = number(detail, "startingBalance");
		for (JsonNode trade : portfolio.trades()) {
			// Tutar ÖNCE yuvarlanır, sonra toplanır (NFR-API-07): 3 × 33,3333 = 99,9999 → 100,00.
			BigDecimal amount = money(number(trade, "price"), number(trade, "quantity"));
			BigDecimal commission = number(trade, "commission");
			expected = isBuy(trade) ? expected.subtract(amount).subtract(commission)
					: expected.add(amount).subtract(commission);
		}
		findings.equal("INV-01", name + " nakdi (başlangıç − alımlar + satışlar − komisyon)", expected, cash);
	}

	private static void checkQuantities(PortfolioView portfolio, List<JsonNode> holdings, Findings findings) {
		Map<String, BigDecimal> held = new HashMap<>();
		Map<String, BigDecimal> reserved = new HashMap<>();
		for (JsonNode holding : holdings) {
			String symbol = holding.path("symbol").asText();
			String name = portfolio.name() + " " + symbol;
			BigDecimal quantity = number(holding, "quantity");
			BigDecimal blocked = number(holding, "reservedQuantity");
			held.merge(symbol, quantity, BigDecimal::add);
			reserved.merge(symbol, blocked, BigDecimal::add);
			findings.require(quantity.signum() > 0, "INV-02", name + " adedi ≥ 1", quantity.toPlainString());
			findings.require(blocked.signum() >= 0 && blocked.compareTo(quantity) <= 0, "INV-02",
					name + " için 0 ≤ bloke adet ≤ adet", "bloke " + blocked + ", adet " + quantity);
		}

		Map<String, BigDecimal> traded = new HashMap<>();
		portfolio.trades().forEach(trade -> traded.merge(trade.path("symbol").asText(),
				isBuy(trade) ? number(trade, "quantity") : number(trade, "quantity").negate(), BigDecimal::add));
		Map<String, BigDecimal> selling = new HashMap<>();
		ofSide(portfolio.pending(), "SELL").forEach(order -> selling.merge(order.path("symbol").asText(),
				number(order, "quantity"), BigDecimal::add));

		// Pozisyonu olmayan varlık da denetlenir: alımı var ama pozisyonu yoksa hisse kaybolmuştur.
		TreeSet<String> symbols = new TreeSet<>(held.keySet());
		symbols.addAll(traded.keySet());
		symbols.addAll(selling.keySet());
		for (String symbol : symbols) {
			String name = portfolio.name() + " " + symbol;
			findings.equal("INV-02", name + " adedi (alımlar − satışlar)", valueOf(traded, symbol), valueOf(held, symbol));
			findings.equal("INV-02", name + " bloke adedi (bekleyen satışların toplamı)", valueOf(selling, symbol),
					valueOf(reserved, symbol));
		}
	}

	private static void checkValues(PortfolioView portfolio, List<JsonNode> holdings, Snapshot now, Findings findings) {
		String name = portfolio.name();
		for (JsonNode holding : holdings) {
			String symbol = holding.path("symbol").asText();
			JsonNode instrument = now.instruments().get(holding.path("instrumentId").asLong());
			findings.require(instrument != null, "INV-03", name + " " + symbol + " varlık listesinde var", "yok");
			if (instrument != null) {
				findings.equal("INV-03", name + " " + symbol + " fiyatı (varlık listesindeki)",
						number(instrument, "currentPrice"), number(holding, "currentPrice"));
			}
			findings.equal("INV-03", name + " " + symbol + " değeri (adet × fiyat)",
					money(number(holding, "currentPrice"), number(holding, "quantity")), number(holding, "marketValue"));
		}
		BigDecimal holdingsValue = number(portfolio.detail(), "holdingsValue");
		findings.equal("INV-03", name + " hisselerinin değeri", sum(holdings, "marketValue"), holdingsValue);
		findings.equal("INV-03", name + " toplam değeri (nakit + hisseler)",
				number(portfolio.detail(), "cashBalance").add(holdingsValue), number(portfolio.detail(), "totalValue"));
	}

	private static BigDecimal money(BigDecimal price, BigDecimal quantity) {
		return price.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
	}

	private static List<JsonNode> ofSide(List<JsonNode> orders, String side) {
		return orders.stream().filter(order -> side.equals(order.path("side").asText())).toList();
	}

	private static boolean isBuy(JsonNode trade) {
		return "BUY".equals(trade.path("side").asText());
	}

	private static BigDecimal valueOf(Map<String, BigDecimal> values, String symbol) {
		return values.getOrDefault(symbol, BigDecimal.ZERO);
	}
}
