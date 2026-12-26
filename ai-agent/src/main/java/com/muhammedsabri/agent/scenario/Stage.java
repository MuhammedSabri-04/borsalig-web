// P-13.3 – Senaryonun istek attığı ve beklediğini denetlediği yer
package com.muhammedsabri.agent.scenario;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;
import com.muhammedsabri.agent.referee.Finding;
import com.muhammedsabri.agent.referee.Referee;

// Durumu değiştiren her istekten sonra hakem de çalışır (INV-01 … 06): senaryo kendi beklediği değere bakarken hakem
// geri kalan her şeyi denetler.
public class Stage {

	// İlk hatadan sonra devam edilmez: sonraki adımlar bozuk duruma dayanır ve asıl hatayı gizleyen bulgular üretir.
	static final class Stopped extends RuntimeException {

		Stopped() {
			super("Senaryo ilk hatada durdu");
		}
	}

	private final World world;
	private final Referee referee;
	private final List<Finding> findings = new ArrayList<>();

	public Stage(World world) {
		this.world = world;
		this.referee = new Referee(world);
	}

	public World world() {
		return world;
	}

	public List<Finding> findings() {
		return List.copyOf(findings);
	}

	// 1'den başlar: investor(1) → "yatirimci1".
	Investor investor(int number) {
		return world.investors().get(number - 1);
	}

	// İsteği atar; cevap kodu beklenenden farklıysa ya da hakem hata bulursa senaryo durur.
	Step act(String rule, int expectedStatus, String user, String method, String path, Object body) {
		Step step = probe(rule, expectedStatus, user, method, path, body);
		if (!method.equals("GET")) {
			findings.addAll(referee.audit());
		}
		stopIfBroken();
		return step;
	}

	// İsteği atar, cevap kodu tutmazsa bulguyu yazar ama ne durur ne de hakemi çalıştırır: birbirinden bağımsız yüzlerce
	// denemede (yetki, sahiplik) her istekten sonra denetim dakikalar sürerdi. Sonda bir kez audit() çağrılır.
	Step probe(String rule, int expectedStatus, String user, String method, String path, Object body) {
		Step step = world.client().send(user, method, path, body);
		note(step.status() == expectedStatus, rule, step.request() + " → " + expectedStatus,
				step.status() + " " + step.response());
		return step;
	}

	List<Step> together(List<Request> requests) {
		List<Step> steps = world.client().sendTogether(requests);
		audit();
		return steps;
	}

	void audit() {
		findings.addAll(referee.audit());
		stopIfBroken();
	}

	void expect(boolean holds, String rule, String expected, String actual) {
		note(holds, rule, expected, actual);
		stopIfBroken();
	}

	// Bulguyu yazar ama durmaz.
	void note(boolean holds, String rule, String expected, String actual) {
		if (!holds) {
			List<Step> steps = world.steps();
			findings.add(Finding.red(rule, expected, actual, steps.isEmpty() ? "başlangıç" : steps.getLast().toString()));
		}
	}

	void stopIfBroken() {
		if (!findings.isEmpty()) {
			throw new Stopped();
		}
	}

	// field: cevaptaki alan adı. Alan yoksa da beklenen değer görülmemiştir.
	void expectMoney(String rule, String what, String expected, JsonNode node, String field) {
		JsonNode actual = node.path(field);
		expect(actual.isNumber() && actual.decimalValue().compareTo(new BigDecimal(expected)) == 0, rule,
				what + " " + field + " = " + expected, actual.isMissingNode() ? "alan yok" : actual.asText());
	}

	void setClock(String time) {
		act("NFR-TST-02", 200, World.VIEWER, "POST", "/api/test/clock?now=" + time, null);
	}

	void setPrice(String symbol, String price) {
		act("NFR-TST-01", 200, World.VIEWER, "POST", "/api/test/prices/" + symbol + "?price=" + price, null);
	}

	Request orderRequest(Investor investor, long portfolioId, String side, String symbol, int quantity) {
		return new Request(investor.name(), "POST", "/api/v1/orders",
				"{\"portfolioId\":%d,\"instrumentId\":%d,\"side\":\"%s\",\"type\":\"MARKET\",\"quantity\":%d}"
						.formatted(portfolioId, world.instrumentId(symbol), side, quantity));
	}

	JsonNode order(String rule, int expectedStatus, Investor investor, long portfolioId, String side, String symbol,
			int quantity) {
		Request request = orderRequest(investor, portfolioId, side, symbol, quantity);
		return act(rule, expectedStatus, request.user(), request.method(), request.path(), request.body()).data();
	}

	JsonNode portfolio(Investor investor, long portfolioId) {
		return act("FR-PRT-03", 200, investor.name(), "GET", "/api/v1/portfolios/" + portfolioId, null).data();
	}

	// Yeniden eskiye: ilk eleman son emirdir (FR-TRD-18).
	JsonNode orders(Investor investor, long portfolioId) {
		return act("FR-TRD-18", 200, investor.name(), "GET", "/api/v1/orders?portfolioId=" + portfolioId, null).data()
				.path("content");
	}

	// 50.000,00 ile BIST ligi: 21 Aralık 11:00'de başlar, 24 Aralık 11:00'de biter.
	JsonNode createLeague(Investor owner) {
		return act("FR-LGE-01", 200, owner.name(), "POST", "/api/v1/leagues",
				Map.of("name", "Ajan ligi", "startingBalance", 50000, "startAt", "2026-12-21T11:00:00", "endAt",
						"2026-12-24T11:00:00", "marketCodes", List.of("BIST")))
				.data();
	}

	void join(int expectedStatus, String rule, Investor investor, JsonNode league) {
		act(rule, expectedStatus, investor.name(), "POST", "/api/v1/leagues/join",
				Map.of("inviteCode", league.path("inviteCode").asText()));
	}

	long leaguePortfolio(Investor investor, JsonNode league) {
		return act("FR-PRT-02", 200, investor.name(), "GET", "/api/v1/portfolios?leagueId=" + league.path("id").asLong(),
				null).data().path(0).path("id").asLong();
	}

	// expected: üstten alta "yatirimci1 50000.00" satırları.
	void expectRanking(String rule, String when, JsonNode league, String... expected) {
		List<String> actual = new ArrayList<>();
		act("FR-LGE-12", 200, investor(1).name(), "GET", "/api/v1/leagues/" + league.path("id").asLong() + "/ranking", null)
				.data().forEach(row -> actual.add(row.path("displayName").asText() + " " + row.path("totalValue").asText()));
		expect(actual.equals(List.of(expected)), rule, when + " sıralama " + List.of(expected), actual.toString());
	}
}
