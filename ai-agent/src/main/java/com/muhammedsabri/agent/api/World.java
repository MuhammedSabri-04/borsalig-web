// P-13.1 – Her denemenin temiz başlangıcı, P-13.3 – varlık numaraları, P-13.5 – LLM'e verilen başlangıç bilgisi
package com.muhammedsabri.agent.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;

// Saat ve fiyatlar başa alınır, yatırımcılar yeniden kaydolur. Böylece bir denemenin bıraktığı bakiye, emir veya fiyat
// sonrakinde yanlış alarm vermez. Veritabanı silinmez, eski kullanıcıların kayıtları durur ama kimse onlara bakmaz.
public class World {

	public static final String ADMIN = "admin";
	public static final String MANAGER = "yonetici";
	public static final String VIEWER = "izleyici";

	// Pazartesi 10:00, BIST açık.
	public static final LocalDateTime START = LocalDateTime.of(2026, 12, 21, 10, 0);

	// V2__seed.sql'deki başlangıç fiyatları.
	private static final Map<String, BigDecimal> SEED_PRICES = Map.ofEntries(
			price("THYAO", "310"), price("GARAN", "130"), price("AKBNK", "65"), price("ASELS", "150"),
			price("TUPRS", "170"), price("BIMAS", "520"),
			price("AAPL", "250"), price("MSFT", "480"), price("NVDA", "180"), price("AMZN", "230"),
			price("BTC", "95000"), price("ETH", "3500"),
			price("USDTRY", "43"), price("EURTRY", "50"));

	private final BorsaligClient client;
	private final List<Investor> investors = new ArrayList<>();
	private final Map<String, Long> instrumentIds = new HashMap<>();
	private int setupSteps;

	private World(String target) {
		this.client = new BorsaligClient(target);
	}

	public static World start(String target, String readyUserPassword, int investorCount) {
		World world = new World(target);
		// ci profilinde açılışta oluşan kullanıcılar (NFR-TST-06).
		world.client.addUser(ADMIN, "admin@borsalig.test", readyUserPassword);
		world.client.addUser(MANAGER, "manager@borsalig.test", readyUserPassword);
		world.client.addUser(VIEWER, "viewer@borsalig.test", readyUserPassword);

		// Önce saat: yatırımcıların kayıt zamanı ve token'ı yeni saatle oluşsun.
		world.require(VIEWER, "POST", "/api/test/clock?now=" + START.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), null);
		world.resetPrices();
		for (int i = 1; i <= investorCount; i++) {
			world.register("yatirimci" + i);
		}
		world.setupSteps = world.client.steps().size();
		return world;
	}

	public BorsaligClient client() {
		return client;
	}

	public List<Investor> investors() {
		return List.copyOf(investors);
	}

	public long instrumentId(String symbol) {
		Long id = instrumentIds.get(symbol);
		if (id == null) {
			throw new IllegalArgumentException("Bilinmeyen sembol: " + symbol);
		}
		return id;
	}

	// Sembol → numara, alfabetik.
	public Map<String, Long> instrumentIds() {
		return new TreeMap<>(instrumentIds);
	}

	public static BigDecimal startPrice(String symbol) {
		return SEED_PRICES.get(symbol);
	}

	public Request orderRequest(Investor investor, long portfolioId, String side, String symbol, int quantity) {
		return new Request(investor.name(), "POST", "/api/v1/orders",
				"{\"portfolioId\":%d,\"instrumentId\":%d,\"side\":\"%s\",\"type\":\"MARKET\",\"quantity\":%d}"
						.formatted(portfolioId, instrumentId(symbol), side, quantity));
	}

	// Denemenin kendi adımları, hazırlık istekleri hariç.
	public List<Step> steps() {
		List<Step> all = client.steps();
		return all.subList(setupSteps, all.size());
	}

	private void resetPrices() {
		for (JsonNode instrument : require(VIEWER, "GET", "/api/v1/instruments?size=100", null).data().path("content")) {
			String symbol = instrument.path("symbol").asText();
			instrumentIds.put(symbol, instrument.path("id").asLong());
			BigDecimal seed = SEED_PRICES.get(symbol);
			if (seed == null) {
				throw new AgentException("World.SEED_PRICES'ta " + symbol + " yok, başlangıç fiyatını ekle");
			}
			if (instrument.path("currentPrice").decimalValue().compareTo(seed) != 0) {
				require(VIEWER, "POST", "/api/test/prices/" + symbol + "?price=" + seed, null);
			}
		}
	}

	private void register(String name) {
		String email = name + "-" + UUID.randomUUID() + "@ajan.test";
		String password = UUID.randomUUID().toString();
		client.addUser(name, email, password);
		JsonNode user = require(BorsaligClient.ANONYMOUS, "POST", "/api/v1/auth/register",
				Map.of("email", email, "password", password, "displayName", name)).data().path("user");
		// Yeni kullanıcının tek portföyü vardır, kişisel portföyü (FR-PRT-01).
		JsonNode portfolio = require(name, "GET", "/api/v1/portfolios", null).data().path(0);
		investors.add(new Investor(name, email, user.path("id").asLong(), portfolio.path("id").asLong()));
	}

	private Step require(String user, String method, String path, Object body) {
		Step step = client.send(user, method, path, body);
		if (step.status() != 200) {
			throw new AgentException("Başlangıç hazırlanamadı: " + step + " " + step.response());
		}
		return step;
	}

	private static Map.Entry<String, BigDecimal> price(String symbol, String price) {
		return Map.entry(symbol, new BigDecimal(price));
	}

	public record Investor(String name, String email, long userId, long portfolioId) {
	}
}
