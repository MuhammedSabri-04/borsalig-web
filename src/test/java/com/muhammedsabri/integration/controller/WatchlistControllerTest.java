// P-9.6 – İzleme listesi adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.service.IWatchlistService;
import com.muhammedsabri.support.TradingIntegrationTest;

class WatchlistControllerTest extends TradingIntegrationTest {

	private static final String WATCHLISTS = "/api/v1/watchlists";

	@Autowired
	private IWatchlistService watchlistService;

	private Investor ali;
	private Investor veli;
	private Long marketId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
		marketId = addMarket("00:00", "00:00", true);
	}

	// ---- Oluşturma ve okuma ----

	@Test
	@DisplayName("FR-WCH-01 / FR-WCH-02 yeni liste boş oluşur, listeler oluşturulma sırasıyla ve sadece sahibine görünür")
	void olusturmaVeListeleme() throws Exception {
		send(post(WATCHLISTS), ali, nameJson("  Yılbaşı ")).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.id").isNumber())
				.andExpect(jsonPath("$.data.name").value("Yılbaşı"))
				.andExpect(jsonPath("$.data.items", hasSize(0)));
		create(ali, "Bankalar");
		create(veli, "Kripto");

		list(ali).andExpect(jsonPath("$.data[*].name", contains("Yılbaşı", "Bankalar")));
		list(veli).andExpect(jsonPath("$.data[*].name", contains("Kripto")));
	}

	@Test
	@DisplayName("FR-WCH-02 / S15 varlıklar sembol sırasında, güncel fiyatıyla döner; pasifleşen varlık active false ile kalır")
	void varliklar() throws Exception {
		Long first = instrument();
		Long second = instrument();
		Long watchlistId = create(ali, "Favoriler");
		addItem(ali, watchlistId, second).andExpect(status().isOk());
		addItem(ali, watchlistId, first).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items", hasSize(2)));
		setPrice(first, "112.3456");
		jdbcTemplate.update("UPDATE instruments SET symbol = 'A' || symbol WHERE id = ?", first);
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", second);

		list(ali).andExpect(jsonPath("$.data", hasSize(1)))
				.andExpect(jsonPath("$.data[0].id").value(watchlistId))
				.andExpect(jsonPath("$.data[0].items[*].instrumentId", contains(first.intValue(), second.intValue())))
				.andExpect(jsonPath("$.data[0].items[0].symbol").value(symbol(first)))
				.andExpect(jsonPath("$.data[0].items[0].name").value("Deneme Varlığı"))
				.andExpect(jsonPath("$.data[0].items[0].currentPrice").value(112.3456))
				.andExpect(jsonPath("$.data[0].items[*].active", contains(true, false)));
	}

	@Test
	@DisplayName("FR-WCH-01 aynı kullanıcının aynı adlı ikinci listesi 409, başka kullanıcınınki 200")
	void ayniAd() throws Exception {
		create(ali, "Favoriler");

		send(post(WATCHLISTS), ali, nameJson(" Favoriler")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message").value("Bu adla bir listeniz var"));
		send(post(WATCHLISTS), veli, nameJson("Favoriler")).andExpect(status().isOk());

		assertThat(count("watchlists", "user_id = ?", ali.userId())).isEqualTo(1);
	}

	@ParameterizedTest(name = "[{index}]")
	@ValueSource(strings = { "", "   ", "123456789012345678901234567890123456789012345678901", "Lis\\u0000te" })
	@DisplayName("FR-WCH-01 / FR-WCH-03 / NFR-API-05 boş, 51 karakterlik ve NUL içeren ad 400 alır")
	void gecersizAd(String name) throws Exception {
		Long watchlistId = create(ali, "Favoriler");

		for (MockHttpServletRequestBuilder request : List.of(post(WATCHLISTS), put(WATCHLISTS + "/" + watchlistId))) {
			send(request, ali, nameJson(name)).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.exception.code").value("1002"))
					.andExpect(jsonPath("$.exception.message", hasSize(1)))
					.andExpect(jsonPath("$.exception.message[0].field").value("name"));
		}
		list(ali).andExpect(jsonPath("$.data[*].name", contains("Favoriler")));
	}

	// ---- Ad değiştirme ve silme ----

	@Test
	@DisplayName("FR-WCH-03 ad değişir, varlıklar kalır; kendi adı yeniden verilebilir, başka listenin adı 409")
	void adDegistirme() throws Exception {
		Long watchlistId = create(ali, "Favoriler");
		create(ali, "Bankalar");
		addItem(ali, watchlistId, instrument());

		rename(ali, watchlistId, "Takip").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(watchlistId))
				.andExpect(jsonPath("$.data.name").value("Takip"))
				.andExpect(jsonPath("$.data.items", hasSize(1)));
		rename(ali, watchlistId, "Takip").andExpect(status().isOk());
		rename(ali, watchlistId, "Bankalar").andExpect(status().isConflict());

		list(ali).andExpect(jsonPath("$.data[*].name", contains("Takip", "Bankalar")));
	}

	@Test
	@DisplayName("FR-WCH-04 liste kayıtlarıyla silinir, varlıklar ve diğer listeler etkilenmez")
	void silme() throws Exception {
		Long instrumentId = instrument();
		Long watchlistId = create(ali, "Favoriler");
		Long other = create(ali, "Bankalar");
		addItem(ali, watchlistId, instrumentId);
		addItem(ali, other, instrumentId);

		remove(ali, watchlistId).andExpect(status().isOk());

		assertThat(count("watchlist_items", "watchlist_id = ?", watchlistId)).isZero();
		assertThat(count("instruments", "id = ?", instrumentId)).isEqualTo(1);
		list(ali).andExpect(jsonPath("$.data[*].id", contains(other.intValue())))
				.andExpect(jsonPath("$.data[0].items", hasSize(1)));
		remove(ali, watchlistId).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("İzleme listesi bulunamadı"));
	}

	// ---- Varlık ekleme ve çıkarma ----

	@Test
	@DisplayName("FR-WCH-05 aynı varlık ikinci kez 409, olmayan varlık ve olmayan liste 404, boş varlık 400")
	void eklenemeyenVarlik() throws Exception {
		Long instrumentId = instrument();
		Long watchlistId = create(ali, "Favoriler");
		addItem(ali, watchlistId, instrumentId).andExpect(status().isOk());

		addItem(ali, watchlistId, instrumentId).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.message").value("Bu varlık listede zaten var"));
		addItem(ali, watchlistId, -1L).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Varlık bulunamadı"));
		addItem(ali, -1L, instrumentId).andExpect(status().isNotFound());
		send(post(WATCHLISTS + "/" + watchlistId + "/items"), ali, "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("instrumentId"));

		assertThat(count("watchlist_items", "watchlist_id = ?", watchlistId)).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-WCH-05 / S15 pasif varlık listeye eklenebilir")
	void pasifVarlik() throws Exception {
		Long instrumentId = instrument();
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", instrumentId);

		addItem(ali, create(ali, "Favoriler"), instrumentId).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[0].active").value(false));
	}

	@Test
	@DisplayName("FR-WCH-06 varlık listeden çıkar, listede olmayan varlık 404")
	void cikarma() throws Exception {
		Long kept = instrument();
		Long removed = instrument();
		Long watchlistId = create(ali, "Favoriler");
		addItem(ali, watchlistId, kept);
		addItem(ali, watchlistId, removed);

		removeItem(ali, watchlistId, removed).andExpect(status().isOk());
		list(ali).andExpect(jsonPath("$.data[0].items[*].instrumentId", contains(kept.intValue())));

		removeItem(ali, watchlistId, removed).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Bu varlık listede yok"));
	}

	// ---- Sahiplik ----

	@Test
	@DisplayName("FR-WCH-07 / INV-07 başkasının listesine dört değiştirme isteği de 403, liste aynı kalır")
	void baskasininListesi() throws Exception {
		Long instrumentId = instrument();
		Long watchlistId = create(ali, "Favoriler");
		addItem(ali, watchlistId, instrumentId);

		for (ResultActions response : List.of(rename(veli, watchlistId, "Benim"), remove(veli, watchlistId),
				addItem(veli, watchlistId, instrument()), removeItem(veli, watchlistId, instrumentId))) {
			response.andExpect(status().isForbidden()).andExpect(jsonPath("$.exception.code").value("1006"));
		}

		list(ali).andExpect(jsonPath("$.data[*].name", contains("Favoriler")))
				.andExpect(jsonPath("$.data[0].items[*].instrumentId", contains(instrumentId.intValue())));
	}

	// ---- Aynı anda gelen istekler ----

	@Test
	@DisplayName("FR-WCH-05 aynı varlığı aynı anda ekleyen iki istekten ikincisi 409 alır, 500 değil")
	void ayniAndaEkleme() throws Exception {
		Long instrumentId = instrument();
		Long watchlistId = create(ali, "Favoriler");

		late(() -> watchlistService.addItem(ali.userId(), watchlistId, new DtoWatchlistItemIU(instrumentId)),
				() -> addItem(ali, watchlistId, instrumentId)).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.message").value("Bu varlık listede zaten var"));

		assertThat(count("watchlist_items", "watchlist_id = ?", watchlistId)).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-WCH-01 aynı adla aynı anda oluşturulan iki listeden ikincisi 409 alır")
	void ayniAndaOlusturma() throws Exception {
		late(() -> watchlistService.create(ali.userId(), new DtoWatchlistIU("Favoriler")),
				() -> send(post(WATCHLISTS), ali, nameJson("Favoriler"))).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.message").value("Bu adla bir listeniz var"));

		assertThat(count("watchlists", "user_id = ?", ali.userId())).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-WCH-05 liste silinirken gelen varlık ekleme 404 alır")
	void silinirkenEkleme() throws Exception {
		Long instrumentId = instrument();
		Long watchlistId = create(ali, "Favoriler");

		late(() -> watchlistService.delete(ali.userId(), watchlistId), () -> addItem(ali, watchlistId, instrumentId))
				.andExpect(status().isNotFound());

		assertThat(count("watchlists", "user_id = ?", ali.userId())).isZero();
	}

	// ---- Yardımcılar ----

	private Long instrument() {
		return addInstrument(marketId, addSector());
	}

	private String symbol(Long instrumentId) {
		return jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class, instrumentId);
	}

	private Long create(Investor user, String name) throws Exception {
		return orderId(send(post(WATCHLISTS), user, nameJson(name)).andExpect(status().isOk()));
	}

	private ResultActions rename(Investor user, Long watchlistId, String name) throws Exception {
		return send(put(WATCHLISTS + "/" + watchlistId), user, nameJson(name));
	}

	private ResultActions remove(Investor user, Long watchlistId) throws Exception {
		return mockMvc.perform(withToken(delete(WATCHLISTS + "/" + watchlistId), user.token()));
	}

	private ResultActions addItem(Investor user, Long watchlistId, Long instrumentId) throws Exception {
		return send(post(WATCHLISTS + "/" + watchlistId + "/items"), user, itemJson(instrumentId));
	}

	private ResultActions removeItem(Investor user, Long watchlistId, Long instrumentId) throws Exception {
		return mockMvc.perform(
				withToken(delete(WATCHLISTS + "/" + watchlistId + "/items/" + instrumentId), user.token()));
	}

	private ResultActions list(Investor user) throws Exception {
		return mockMvc.perform(withToken(get(WATCHLISTS), user.token())).andExpect(status().isOk());
	}

	private ResultActions send(MockHttpServletRequestBuilder request, Investor user, String json) throws Exception {
		return mockMvc.perform(withToken(withBody(request, json), user.token()));
	}

	private static String nameJson(String name) {
		return "{\"name\": \"" + name + "\"}";
	}

	private static String itemJson(Long instrumentId) {
		return "{\"instrumentId\": " + instrumentId + "}";
	}
}
