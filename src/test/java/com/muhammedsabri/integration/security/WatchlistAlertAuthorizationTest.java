// P-9.6 – İzleme listesi, fiyat alarmı ve bildirim adreslerinde yetki, P-9.7 – bildirim silme
package com.muhammedsabri.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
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
	private static final String ALERTS = "/api/v1/alerts";
	private static final String NOTIFICATIONS = "/api/v1/notifications";

	// Listeyi ve alarmı yatırımcıyken kurar, sonra rolü değişir: istekler geçerlidir, eksik olan sadece yetki kodudur.
	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER", "VIEWER" })
	@DisplayName("FR-WCH-08 / FR-ALR-09 / INV-08 / NFR-SEC-05 yetkisi olmayan rol kendi listesini ve alarmını bile kullanamaz")
	void yetkisizRol(RoleName role) throws Exception {
		Investor user = investor("100.00");
		Long instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
		Long watchlistId = addWatchlist(user, instrumentId);
		Long alertId = addAlert(user, instrumentId);
		changeRole(user, role);

		List<MockHttpServletRequestBuilder> requests = new ArrayList<>(watchlistRequests(watchlistId, instrumentId));
		requests.addAll(alertRequests(alertId, instrumentId));
		for (MockHttpServletRequestBuilder request : requests) {
			mockMvc.perform(withToken(request, user.token())).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
		assertThat(count("watchlists", "user_id = ? AND name = 'Favoriler'", user.userId())).isEqualTo(1);
		assertThat(count("watchlist_items", "watchlist_id = ?", watchlistId)).isEqualTo(1);
		assertThat(count("price_alerts", "user_id = ?", user.userId())).isEqualTo(1);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(RoleName.class)
	@DisplayName("FR-NTF-01 / FR-NTF-07 / FR-NTF-08 bildirim adresleri yetki kodu istemez, dört rol de kendi bildirimlerini okur ve siler")
	void herRolBildirim(RoleName role) throws Exception {
		Investor user = account(role, "100.00");
		Long notificationId = addNotification(user);

		for (MockHttpServletRequestBuilder request : notificationRequests(notificationId)) {
			mockMvc.perform(withToken(request, user.token())).andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 bütün izleme listesi, alarm ve bildirim adresleri tokensız 401 alır")
	void tokensiz() throws Exception {
		Long instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
		Investor user = investor("100.00");
		List<MockHttpServletRequestBuilder> requests = new ArrayList<>(
				watchlistRequests(addWatchlist(user, instrumentId), instrumentId));
		requests.addAll(alertRequests(addAlert(user, instrumentId), instrumentId));
		requests.addAll(notificationRequests(addNotification(user)));

		for (MockHttpServletRequestBuilder request : requests) {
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

	private Long addAlert(Investor owner, Long instrumentId) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO price_alerts (user_id, instrument_id, condition, target_price, created_at)
				VALUES (?, ?, 'ABOVE', 110, ?) RETURNING id""", Long.class, owner.userId(), instrumentId, LOGIN);
	}

	private static List<MockHttpServletRequestBuilder> alertRequests(Long alertId, Long instrumentId) {
		return List.of(get(ALERTS), withBody(post(ALERTS), """
				{"instrumentId": %d, "condition": "ABOVE", "targetPrice": 110}""".formatted(instrumentId)),
				delete(ALERTS + "/" + alertId));
	}

	private Long addNotification(Investor owner) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO notifications (user_id, type, title, body, created_at)
				VALUES (?, 'PRICE_ALERT', 'Başlık', 'Metin', ?) RETURNING id""", Long.class, owner.userId(), LOGIN);
	}

	private static List<MockHttpServletRequestBuilder> notificationRequests(Long notificationId) {
		return List.of(get(NOTIFICATIONS), get(NOTIFICATIONS + "/unread-count"),
				put(NOTIFICATIONS + "/" + notificationId + "/read"), put(NOTIFICATIONS + "/read-all"),
				delete(NOTIFICATIONS + "/" + notificationId), delete(NOTIFICATIONS + "/read"));
	}

	private static List<MockHttpServletRequestBuilder> watchlistRequests(Long watchlistId, Long instrumentId) {
		String path = WATCHLISTS + "/" + watchlistId;
		return List.of(get(WATCHLISTS), withBody(post(WATCHLISTS), "{\"name\": \"Yeni\"}"),
				withBody(put(path), "{\"name\": \"Yeni\"}"),
				withBody(post(path + "/items"), "{\"instrumentId\": " + instrumentId + "}"),
				delete(path + "/items/" + instrumentId), delete(path));
	}
}
