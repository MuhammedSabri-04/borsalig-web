// P-13.3 – Sabit senaryo 10
package com.muhammedsabri.agent.scenario;

import java.math.BigInteger;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;

public class BrokenRequestScenario implements FixedScenario {

	// Long'a sığmayan ilk sayı.
	private static final String TOO_BIG = "9223372036854775808";
	private static final String LONG_TEXT = "a".repeat(5000);

	private static final List<String> IDS = List.of("0", "-1", TOO_BIG, "abc");
	private static final List<String> QUERY_VALUES = List.of("0", "-1", TOO_BIG, "abc", LONG_TEXT, "a%00b");
	private static final List<String> BODIES = List.of("", "{}", "{\"");

	private static final JsonNodeFactory JSON = JsonNodeFactory.instance;
	// Boş nesne hiçbir alanın tipi değildir. NUL karakterini PostgreSQL metin içinde kabul etmez.
	private static final List<JsonNode> FIELD_VALUES = List.of(JSON.nullNode(), JSON.objectNode(), JSON.numberNode(-1),
			JSON.numberNode(0), JSON.numberNode(new BigInteger(TOO_BIG)), JSON.textNode(LONG_TEXT), JSON.textNode("a\0b"));

	private static final Pattern PATH_ID = Pattern.compile("\\{\\w+}");

	@Override
	public String name() {
		return "Bozuk istekler";
	}

	@Override
	public List<String> rules() {
		return List.of("NFR-API-09");
	}

	@Override
	public int investors() {
		return 1;
	}

	// Cevap kodu burada denetlenmez: 5xx'i sondaki denetimde hakem bulur.
	@Override
	public void play(Stage stage) {
		for (Swagger.Operation operation : Swagger.read(stage.world())) {
			// Tabloda olmayan endpoint'i 9. senaryo raporlar.
			EndpointTable.find(operation.method(), operation.path())
					.ifPresent(endpoint -> breakRequest(stage, endpoint, operation.queryNames()));
		}
		stage.audit();
	}

	private static void breakRequest(Stage stage, Endpoint endpoint, List<String> queryNames) {
		String user = userFor(endpoint);
		String path = realIds(stage, endpoint.path());
		String query = endpoint.query() == null ? "" : endpoint.query()
				.replace(String.valueOf(Endpoint.MISSING_ID), String.valueOf(stage.investor(1).portfolioId()));
		ObjectNode body = endpoint.body() == null ? null : withRealIds(stage, endpoint);

		Matcher id = PATH_ID.matcher(endpoint.path());
		while (id.find()) {
			for (String value : IDS) {
				String broken = endpoint.path().substring(0, id.start()) + value + endpoint.path().substring(id.end());
				send(stage, user, endpoint, withMissingIds(broken), query, body == null ? null : body.toString());
			}
		}
		for (String name : queryNames) {
			for (String value : QUERY_VALUES) {
				// Zorunlu parametrenin kendisi bozuluyorsa sağlamı ayrıca gönderilmez.
				String rest = query.startsWith(name + "=") || query.isEmpty() ? "" : query + "&";
				send(stage, user, endpoint, path, rest + name + "=" + value, null);
			}
		}
		if (body == null) {
			return;
		}
		BODIES.forEach(broken -> send(stage, user, endpoint, path, query, broken));
		for (String field : body.propertyStream().map(each -> each.getKey()).toList()) {
			for (JsonNode value : FIELD_VALUES) {
				send(stage, user, endpoint, path, query, Json.write(body.deepCopy().set(field, value)));
			}
		}
	}

	private static void send(Stage stage, String user, Endpoint endpoint, String path, String query, String body) {
		stage.world().client().send(user, endpoint.method(), path + (query.isEmpty() ? "" : "?" + query), body);
	}

	// İsteği yetkili biri atar, yoksa bozuk değer iş kurallarına ulaşmadan 403 alırdı.
	private static String userFor(Endpoint endpoint) {
		if (endpoint.isOpen()) {
			return BorsaligClient.ANONYMOUS;
		}
		boolean investorMay = !endpoint.needsCode()
				|| EndpointTable.CODES_BY_USER.get(EndpointTable.INVESTOR).contains(endpoint.access());
		return investorMay ? EndpointTable.INVESTOR : World.ADMIN;
	}

	// Yatırımcının kendi portföyü ve gerçek bir varlık okunur. Geri kalan id'ler var olmayandır: hazır kullanıcılar,
	// roller ve piyasalar değişmez.
	private static String realIds(Stage stage, String path) {
		return withMissingIds(path
				.replace("/api/v1/portfolios/{id}", "/api/v1/portfolios/" + stage.investor(1).portfolioId())
				.replace("/api/v1/instruments/{id}", "/api/v1/instruments/" + stage.world().instrumentId("THYAO")));
	}

	private static String withMissingIds(String path) {
		return PATH_ID.matcher(path).replaceAll(String.valueOf(Endpoint.MISSING_ID));
	}

	private static ObjectNode withRealIds(Stage stage, Endpoint endpoint) {
		Investor investor = stage.investor(1);
		ObjectNode body = (ObjectNode) Json.parse(endpoint.body());
		if (body.has("portfolioId")) {
			body.put("portfolioId", investor.portfolioId());
		}
		if (body.has("instrumentId")) {
			body.put("instrumentId", stage.world().instrumentId("THYAO"));
		}
		return body;
	}
}
