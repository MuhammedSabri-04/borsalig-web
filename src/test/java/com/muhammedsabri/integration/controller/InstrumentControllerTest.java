// P-6.8 – Varlık adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.AuthIntegrationTest;

// Her test kendi piyasasını kurar ve listeyi onun koduyla süzer: seed varlıkları ve diğer testlerin verisi karışmaz.
class InstrumentControllerTest extends AuthIntegrationTest {

	private static final String INSTRUMENTS = "/api/v1/instruments";
	private static final String ADMIN = "/api/v1/admin/instruments";
	private static final char NUL = 0;

	private String investor;
	private String manager;
	private Long marketId;
	private String market;
	private Long sectorId;

	@BeforeEach
	void setUp() throws Exception {
		investor = registerAs(RoleName.INVESTOR);
		manager = registerAs(RoleName.MARKET_MANAGER);
		marketId = addMarket("10:00", "18:00", true);
		market = marketCode(marketId);
		sectorId = addSector();
	}

	@ParameterizedTest(name = "q={0}")
	@ValueSource(strings = { "thy", "TÜRK", "YOLLARI", "yollari", " hava " })
	@DisplayName("FR-MKT-03 arama sembolde ve adda, büyük-küçük harf ve ı/i ayırmadan THYAO'yu bulur")
	void arama(String q) throws Exception {
		mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", "BIST").param("q", q))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].symbol", contains("THYAO")));
	}

	@Test
	@DisplayName("FR-MKT-03 aramada yüzde ve alt çizgi joker sayılmaz")
	void jokerYok() throws Exception {
		for (String q : List.of("%", "_")) {
			mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", "BIST").param("q", q))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content", empty()))
					.andExpect(jsonPath("$.data.totalElements").value(0));
		}
	}

	@Test
	@DisplayName("FR-MKT-03 piyasa ve sektör birlikte süzer, liste sembole göre sıralıdır; olmayan piyasa boş liste verir")
	void suzmeVeSiralama() throws Exception {
		Long digerSektor = addSector();
		String c = createInstrument("C" + newCode(), sectorId);
		String a = createInstrument("A" + newCode(), sectorId);
		String b = createInstrument("B" + newCode(), digerSektor);

		list(investor).andExpect(jsonPath("$.data.content[*].symbol", contains(a, b, c)));
		mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", market)
				.param("sector", sectorId.toString()))
				.andExpect(jsonPath("$.data.content[*].symbol", contains(a, c)));
		mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", "YOK"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content", empty()));
	}

	@Test
	@DisplayName("NFR-API-04 45 varlık 20'şerlik 3 sayfadır, son sayfada 5 varlık vardır; parametresiz istek ilk 20'yi verir")
	void sayfalama() throws Exception {
		jdbcTemplate.update("""
				INSERT INTO instruments (market_id, sector_id, symbol, name, current_price)
				SELECT ?, ?, ? || 'N' || n, 'Deneme Varlığı', 100.0000 FROM generate_series(1, 45) n""",
				marketId, sectorId, market);

		list(investor).andExpect(jsonPath("$.data.page").value(0))
				.andExpect(jsonPath("$.data.size").value(20))
				.andExpect(jsonPath("$.data.content", hasSize(20)))
				.andExpect(jsonPath("$.data.totalElements").value(45))
				.andExpect(jsonPath("$.data.totalPages").value(3));
		mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", market).param("size", "20")
				.param("page", "2"))
				.andExpect(jsonPath("$.data.page").value(2))
				.andExpect(jsonPath("$.data.content", hasSize(5)));
	}

	static Stream<Arguments> gecersizParametreler() {
		return Stream.of(
				Arguments.of("page", "-1", "Sayfa numarası 0'dan küçük olamaz"),
				Arguments.of("page", "1000001", "Sayfa numarası en fazla 1000000 olabilir"),
				Arguments.of("page", "abc", "Geçersiz değer"),
				Arguments.of("size", "0", "Sayfa boyutu en az 1 olabilir"),
				Arguments.of("size", "101", "Sayfa boyutu en fazla 100 olabilir"),
				Arguments.of("sector", "abc", "Geçersiz değer"),
				Arguments.of("q", "thy" + NUL, "Arama metni geçersiz karakter içeriyor"));
	}

	@ParameterizedTest(name = "{0} → {2}")
	@MethodSource("gecersizParametreler")
	@DisplayName("NFR-API-04 / NFR-API-05 geçersiz sorgu parametresi 400, alan adı ve Türkçe mesaj alır")
	void gecersizParametre(String ad, String deger, String mesaj) throws Exception {
		mockMvc.perform(withToken(get(INSTRUMENTS), investor).param(ad, deger))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message", hasSize(1)))
				.andExpect(jsonPath("$.exception.message[0].field").value(ad))
				.andExpect(jsonPath("$.exception.message[0].message").value(mesaj));
	}

	@Test
	@DisplayName("FR-MKT-03 pasif varlık ve pasif piyasanın varlığı sadece yetkisi olana, o da isterse görünür")
	void pasifVarlik() throws Exception {
		Long pasif = addInstrument(marketId, sectorId);
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", pasif);
		Long pasifPiyasa = addMarket("10:00", "18:00", false);
		Long pasifPiyasadaki = addInstrument(pasifPiyasa, sectorId);

		for (String kod : List.of(market, marketCode(pasifPiyasa))) {
			MockHttpServletRequestBuilder parametresiz = get(INSTRUMENTS).param("market", kod);
			mockMvc.perform(withToken(parametresiz, manager)).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content", empty()));
			// Yetkisi olmayan kullanıcıda parametre yok sayılır, 403 dönmez.
			mockMvc.perform(withToken(get(INSTRUMENTS), investor).param("market", kod).param("includeInactive", "true"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content", empty()));
		}
		mockMvc.perform(withToken(get(INSTRUMENTS), manager).param("sector", sectorId.toString())
				.param("includeInactive", "true"))
				.andExpect(jsonPath("$.data.totalElements").value(2))
				.andExpect(jsonPath("$.data.content[?(@.id==%d)].active", pasif).value(contains(false)))
				.andExpect(jsonPath("$.data.content[?(@.id==%d)].active", pasifPiyasadaki).value(contains(true)));
	}

	@Test
	@DisplayName("FR-MKT-04 / NFR-API-07 varlık detayı bütün alanlarıyla döner, fiyat sayıdır; pasif varlık da görünür")
	void detay() throws Exception {
		Long id = addInstrument(marketId, sectorId);
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", id);

		detail(id).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(id))
				.andExpect(jsonPath("$.data.symbol").isString())
				.andExpect(jsonPath("$.data.name").value("Deneme Varlığı"))
				.andExpect(jsonPath("$.data.marketCode").value(market))
				.andExpect(jsonPath("$.data.sectorId").value(sectorId))
				.andExpect(jsonPath("$.data.sectorName").isString())
				.andExpect(jsonPath("$.data.currentPrice").value(100.0))
				.andExpect(jsonPath("$.data.active").value(false));
	}

	@Test
	@DisplayName("FR-MKT-04 olmayan varlık 404, sayı olmayan id 400 alır")
	void olmayanVarlik() throws Exception {
		mockMvc.perform(withToken(get(INSTRUMENTS + "/999999"), investor)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.code").value("1001"));
		mockMvc.perform(withToken(get(INSTRUMENTS + "/abc"), investor)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("id"));
	}

	// Kayıtlar ikişer ikişer aynı saniyededir (test saati durunca böyle olur): sıralarını id belirler.
	@Test
	@DisplayName("FR-MKT-05 fiyat geçmişi son kayıtları eskiden yeniye verir, limit verilmezse 100")
	void fiyatGecmisi() throws Exception {
		Long id = addInstrument(marketId, sectorId);
		jdbcTemplate.update("""
				INSERT INTO price_history (instrument_id, price, recorded_at)
				SELECT ?, n, TIMESTAMP '2026-12-21 10:00:00' + (n / 2) * INTERVAL '1 minute'
				FROM generate_series(1, 120) n ORDER BY n""", id);

		Double[] sonYuz = IntStream.rangeClosed(21, 120).mapToObj(Double::valueOf).toArray(Double[]::new);
		prices(id, null).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].price", contains(sonYuz)))
				.andExpect(jsonPath("$.data[99].recordedAt").value("2026-12-21T11:00:00"));
		prices(id, "2").andExpect(jsonPath("$.data[*].price", contains(119.0, 120.0)));
	}

	@Test
	@DisplayName("FR-MKT-05 limit 1 ile 1000 arasındadır, aykırıysa 400; olmayan varlık 404")
	void fiyatGecmisiHatalari() throws Exception {
		Long id = addInstrument(marketId, sectorId);

		for (String limit : List.of("0", "1001", "abc")) {
			prices(id, limit).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.exception.message[*].field", contains("limit")));
		}
		prices(999999L, null).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("FR-MKT-10 küçük harfli sembol büyük harfle saklanır, ikinci kez 409; geçmişteki tek kayıt başlangıç fiyatıdır")
	void varlikEkleme() throws Exception {
		String symbol = newCode();
		String json = createJson(marketId, sectorId, symbol.toLowerCase(Locale.ROOT), "48.5");

		Long id = createdId(send(post(ADMIN), json).andExpect(jsonPath("$.data.symbol").value(symbol))
				.andExpect(jsonPath("$.data.marketCode").value(market))
				.andExpect(jsonPath("$.data.currentPrice").value(48.5))
				.andExpect(jsonPath("$.data.active").value(true)));

		prices(id, null).andExpect(jsonPath("$.data[*].price", contains(48.5)))
				.andExpect(jsonPath("$.data[0].recordedAt").value("2026-12-21T10:00:00"));
		send(post(ADMIN), json).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message").value("Bu sembol kayıtlı"));
	}

	@Test
	@DisplayName("FR-MKT-10 başlangıç fiyatı 0 ise 400, olmayan piyasa ve sektör 404 alır, varlık eklenmez")
	void varlikEklemeHatalari() throws Exception {
		send(post(ADMIN), createJson(marketId, sectorId, newCode(), "0")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("initialPrice")));
		send(post(ADMIN), createJson(999999L, sectorId, newCode(), "1")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Piyasa bulunamadı"));
		send(post(ADMIN), createJson(marketId, 999999L, newCode(), "1")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Sektör bulunamadı"));

		list(manager).andExpect(jsonPath("$.data.content", empty()));
	}

	@Test
	@DisplayName("FR-MKT-11 ad, sektör ve aktiflik değişir; istekteki fiyat alanları yok sayılır")
	void varlikDuzenleme() throws Exception {
		Long id = addInstrument(marketId, sectorId);
		Long yeniSektor = addSector();

		send(put(ADMIN + "/" + id), """
				{"name": " Yeni Ad ", "sectorId": %d, "active": false, "currentPrice": 1, "initialPrice": 1}"""
				.formatted(yeniSektor)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("Yeni Ad"));

		// Kaydedildiği, ayrı bir istekle okunarak görülür.
		detail(id).andExpect(jsonPath("$.data.name").value("Yeni Ad"))
				.andExpect(jsonPath("$.data.sectorId").value(yeniSektor))
				.andExpect(jsonPath("$.data.active").value(false))
				.andExpect(jsonPath("$.data.currentPrice").value(100.0));
	}

	@Test
	@DisplayName("FR-MKT-11 olmayan varlık veya sektör 404, eksik alanlar 400 alır")
	void varlikDuzenlemeHatalari() throws Exception {
		Long id = addInstrument(marketId, sectorId);

		send(put(ADMIN + "/999999"), updateJson(sectorId)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Varlık bulunamadı"));
		send(put(ADMIN + "/" + id), updateJson(999999L)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Sektör bulunamadı"));
		send(put(ADMIN + "/" + id), "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message", hasSize(3)));
	}

	@Test
	@DisplayName("FR-MKT-12 ilişkisi olmayan varlık fiyat geçmişiyle birlikte silinir, sonra 404 alır")
	void iliskisizVarlikSilinir() throws Exception {
		Long id = createdId(send(post(ADMIN), createJson(marketId, sectorId, newCode(), "10")));

		remove(id).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		detail(id).andExpect(status().isNotFound());
		remove(id).andExpect(status().isNotFound());
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM price_history WHERE instrument_id = ?",
				Integer.class, id)).isZero();
	}

	@Test
	@DisplayName("FR-MKT-12 emri, pozisyonu, alarmı veya izleme kaydı olan varlık 422 alır ve yerinde kalır")
	void kullanilanVarlikSilinemez() throws Exception {
		Portfolio portfolio = testData.personalPortfolio(testData.user());
		Long portfolioId = portfolio.getId();
		Long userId = portfolio.getUser().getId();
		Long emirli = addInstrument(marketId, sectorId);
		Long pozisyonlu = addInstrument(marketId, sectorId);
		Long alarmli = addInstrument(marketId, sectorId);
		Long izlenen = addInstrument(marketId, sectorId);
		jdbcTemplate.update("""
				INSERT INTO orders (portfolio_id, instrument_id, side, quantity, status, created_at)
				VALUES (?, ?, 'BUY', 1, 'CANCELLED', TIMESTAMP '2026-12-21 10:00:00')""", portfolioId, emirli);
		jdbcTemplate.update("""
				INSERT INTO holdings (portfolio_id, instrument_id, quantity, avg_cost) VALUES (?, ?, 1, 100)""",
				portfolioId, pozisyonlu);
		jdbcTemplate.update("""
				INSERT INTO price_alerts (user_id, instrument_id, condition, target_price, created_at)
				VALUES (?, ?, 'ABOVE', 120, TIMESTAMP '2026-12-21 10:00:00')""", userId, alarmli);
		Long watchlistId = jdbcTemplate.queryForObject(
				"INSERT INTO watchlists (user_id, name) VALUES (?, 'Listem') RETURNING id", Long.class, userId);
		jdbcTemplate.update("INSERT INTO watchlist_items (watchlist_id, instrument_id) VALUES (?, ?)", watchlistId,
				izlenen);

		for (Long id : List.of(emirli, pozisyonlu, alarmli, izlenen)) {
			remove(id).andExpect(status().isUnprocessableEntity())
					.andExpect(jsonPath("$.exception.code").value("1004"));
			detail(id).andExpect(status().isOk());
		}
	}

	private ResultActions list(String token) throws Exception {
		return mockMvc.perform(withToken(get(INSTRUMENTS), token).param("market", market)).andExpect(status().isOk());
	}

	private ResultActions detail(Long id) throws Exception {
		return mockMvc.perform(withToken(get(INSTRUMENTS + "/" + id), investor));
	}

	private ResultActions prices(Long id, String limit) throws Exception {
		MockHttpServletRequestBuilder request = get(INSTRUMENTS + "/" + id + "/prices");
		return mockMvc.perform(withToken(limit == null ? request : request.param("limit", limit), investor));
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
		return mockMvc.perform(withToken(withBody(request, json), manager));
	}

	private ResultActions remove(Long id) throws Exception {
		return mockMvc.perform(withToken(delete(ADMIN + "/" + id), manager));
	}

	// Sembolü döner.
	private String createInstrument(String symbol, Long sector) throws Exception {
		send(post(ADMIN), createJson(marketId, sector, symbol, "100")).andExpect(status().isOk());
		return symbol;
	}

	private String marketCode(Long id) {
		return jdbcTemplate.queryForObject("SELECT code FROM markets WHERE id = ?", String.class, id);
	}

	private static Long createdId(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private static String createJson(Long marketId, Long sectorId, String symbol, String price) {
		return """
				{"marketId": %d, "sectorId": %d, "symbol": "%s", "name": "Deneme Varlığı", "initialPrice": %s}"""
				.formatted(marketId, sectorId, symbol, price);
	}

	private static String updateJson(Long sectorId) {
		return """
				{"name": "Yeni Ad", "sectorId": %d, "active": true}""".formatted(sectorId);
	}
}
