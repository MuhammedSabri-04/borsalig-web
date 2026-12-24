// P-9.6 – İzleme listesi adreslerinde yetki
package com.muhammedsabri.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

class WatchlistAlertAuthorizationTest extends TradingIntegrationTest {

	private static final String WATCHLISTS = "/api/v1/watchlists";

	// Listeyi yatırımcıyken kurar, sonra rolü değişir: istekler geçerlidir, eksik olan sadece yetki kodudur.
	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER", "VIEWER" })
	@DisplayName("FR-WCH-08 / INV-08 / NFR-SEC-05 yetkisi olmayan rol kendi izleme listesini bile kullanamaz")
	void yetkisizRolIzlemeListesi(RoleName role) throws Exception {
		Investor user = investor("100.00");
		Long instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
		Long watchlistId = addWatchlist(user, instrumentId);
		changeRole(user, role);

		for (MockHttpServletRequestBuilder request : watchlistRequests(watchlistId, instrumentId)) {
			mockMvc.perform(withToken(request, user.token())).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
		assertThat(count("watchlists", "user_id = ? AND name = 'Favoriler'", user.userId())).isEqualTo(1);
		assertThat(count("watchlist_items", "watchlist_id = ?", watchlistId)).isEqualTo(1);
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 bütün izleme listesi adresleri tokensız 401 alır")
	void tokensiz() throws Exception {
		Long instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
		Long watchlistId = addWatchlist(investor("100.00"), instrumentId);

		for (MockHttpServletRequestBuilder request : watchlistRequests(watchlistId, instrumentId)) {
			mockMvc.perform(request).andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.exception.code").value("1005"));
		}
	}

	private Long addWatchlist(Investor owner, Long instrumentId) {
		Long watchlistId = jdbcTemplate.queryForObject(
				"INSERT INTO watchlists (user_id, name) VALUES (?, 'Favoriler') RETURNING id", Long.class, owner.userId());
		jdbcTemplate.update("INSERT INTO watchlist_items (watchlist_id, instrument_id) VALUES (?, ?)", watchlistId,
				instrumentId);
		return watchlistId;
	}

	private static List<MockHttpServletRequestBuilder> watchlistRequests(Long watchlistId, Long instrumentId) {
		String path = WATCHLISTS + "/" + watchlistId;
		return List.of(get(WATCHLISTS), withBody(post(WATCHLISTS), "{\"name\": \"Yeni\"}"),
				withBody(put(path), "{\"name\": \"Yeni\"}"),
				withBody(post(path + "/items"), "{\"instrumentId\": " + instrumentId + "}"),
				delete(path + "/items/" + instrumentId), delete(path));
	}
}
