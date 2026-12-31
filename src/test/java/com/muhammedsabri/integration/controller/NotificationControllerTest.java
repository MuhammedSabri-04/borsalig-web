// P-9.6 – Bildirim adresleri (API üzerinden, gerçek PostgreSQL ile), P-9.7 – silme
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.support.TradingIntegrationTest;

class NotificationControllerTest extends TradingIntegrationTest {

	private static final String NOTIFICATIONS = "/api/v1/notifications";

	private Investor ali;
	private Investor veli;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
	}

	@Test
	@DisplayName("FR-NTF-01 / NFR-API-04 bildirimler sayfalı, yeniden eskiye ve sadece sahibine görünür; zaman eşitse büyük id önce")
	void listeleme() throws Exception {
		Long newest = add(ali, "Üçüncü", "2026-12-21 09:30:00");
		Long oldest = add(ali, "İlk", "2026-12-21 09:00:00");
		Long sameTime = add(ali, "İkinci", "2026-12-21 09:00:00");
		add(veli, "Veli'nin", "2026-12-21 09:45:00");

		list(ali, "").andExpect(jsonPath("$.data.totalElements").value(3))
				.andExpect(jsonPath("$.data.page").value(0))
				.andExpect(jsonPath("$.data.size").value(20))
				.andExpect(jsonPath("$.data.content[*].id",
						contains(newest.intValue(), sameTime.intValue(), oldest.intValue())))
				.andExpect(jsonPath("$.data.content[0].type").value("PRICE_ALERT"))
				.andExpect(jsonPath("$.data.content[0].title").value("Üçüncü"))
				.andExpect(jsonPath("$.data.content[0].body").value("Deneme metni"))
				.andExpect(jsonPath("$.data.content[0].read").value(false))
				.andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-21T09:30:00"));
		list(ali, "?page=1&size=2").andExpect(jsonPath("$.data.totalPages").value(2))
				.andExpect(jsonPath("$.data.content[*].id", contains(oldest.intValue())));
		list(investor("100.00"), "").andExpect(jsonPath("$.data.content", hasSize(0)));
	}

	@Test
	@DisplayName("FR-NTF-02 / FR-NTF-04 3 bildirimden 1'i okununca sayı 2 olur, aynı isteğin tekrarı 200 alır")
	void okundu() throws Exception {
		add(ali, "Bir", "2026-12-21 09:00:00");
		Long read = add(ali, "İki", "2026-12-21 09:10:00");
		add(ali, "Üç", "2026-12-21 09:20:00");
		assertUnread(ali, 3);

		for (int i = 0; i < 2; i++) {
			markRead(ali, read).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(read))
					.andExpect(jsonPath("$.data.read").value(true));
			assertUnread(ali, 2);
		}
		list(ali, "").andExpect(jsonPath("$.data.content[*].read", contains(false, true, false)));
	}

	@Test
	@DisplayName("FR-NTF-03 hepsi okununca sayı 0 olur, başka kullanıcının bildirimi okunmamış kalır")
	void hepsiOkundu() throws Exception {
		add(ali, "Bir", "2026-12-21 09:00:00");
		add(ali, "İki", "2026-12-21 09:10:00");
		add(veli, "Veli'nin", "2026-12-21 09:00:00");

		// Okunacak bildirim kalmadığında da 200 döner.
		for (int i = 0; i < 2; i++) {
			mockMvc.perform(withToken(put(NOTIFICATIONS + "/read-all"), ali.token())).andExpect(status().isOk())
					.andExpect(jsonPath("$.result").value(true));
			assertUnread(ali, 0);
		}
		assertUnread(veli, 1);
	}

	@Test
	@DisplayName("FR-NTF-02 / INV-07 başkasının bildirimi 403 alır ve okunmamış kalır, olmayan bildirim 404")
	void baskasininBildirimi() throws Exception {
		Long notificationId = add(ali, "Bir", "2026-12-21 09:00:00");

		markRead(veli, notificationId).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.exception.code").value("1006"));
		assertUnread(ali, 1);
		markRead(ali, -1L).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Bildirim bulunamadı"));
	}

	@Test
	@DisplayName("FR-NTF-07 / FR-NTF-04 okunmamış bildirim silinince listeden kalkar ve sayı 3'ten 2'ye iner, ikinci silme 404 alır")
	void silme() throws Exception {
		Long oldest = add(ali, "Bir", "2026-12-21 09:00:00");
		Long removed = add(ali, "İki", "2026-12-21 09:10:00");
		Long newest = add(ali, "Üç", "2026-12-21 09:20:00");
		assertUnread(ali, 3);

		assertDeleted(remove(ali, "/" + removed));
		list(ali, "").andExpect(jsonPath("$.data.content[*].id", contains(newest.intValue(), oldest.intValue())));
		assertUnread(ali, 2);

		remove(ali, "/" + removed).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Bildirim bulunamadı"));
		assertUnread(ali, 2);
	}

	@Test
	@DisplayName("FR-NTF-07 / INV-07 başkasının bildirimini silme isteği 403 alır, bildirim sahibinin listesinde kalır")
	void baskasininBildiriminiSilme() throws Exception {
		Long notificationId = add(ali, "Bir", "2026-12-21 09:00:00");

		remove(veli, "/" + notificationId).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.exception.code").value("1006"));

		list(ali, "").andExpect(jsonPath("$.data.content[*].id", contains(notificationId.intValue())));
		assertUnread(ali, 1);
	}

	// "/read" adresi "/{id}" ile karışsaydı "read" sayıya çevrilemez, istek 400 alırdı.
	@Test
	@DisplayName("FR-NTF-08 / INV-07 okunmuşları silme sadece isteği yapanın okunmuş bildirimlerini siler")
	void okunmuslariSilme() throws Exception {
		Long firstRead = add(ali, "Bir", "2026-12-21 09:00:00");
		Long secondRead = add(ali, "İki", "2026-12-21 09:10:00");
		Long unread = add(ali, "Üç", "2026-12-21 09:20:00");
		Long velisRead = add(veli, "Veli'nin", "2026-12-21 09:00:00");
		markRead(ali, firstRead).andExpect(status().isOk());
		markRead(ali, secondRead).andExpect(status().isOk());
		markRead(veli, velisRead).andExpect(status().isOk());

		assertDeleted(remove(ali, "/read"));

		list(ali, "").andExpect(jsonPath("$.data.content[*].id", contains(unread.intValue())));
		assertUnread(ali, 1);
		list(veli, "").andExpect(jsonPath("$.data.content[*].id", contains(velisRead.intValue())));
	}

	@Test
	@DisplayName("FR-NTF-08 silinecek okunmuş bildirim yokken de 200 döner, okunmamışlar kalır")
	void silinecekBildirimYok() throws Exception {
		assertDeleted(remove(ali, "/read"));

		Long unread = add(ali, "Bir", "2026-12-21 09:00:00");
		assertDeleted(remove(ali, "/read"));

		list(ali, "").andExpect(jsonPath("$.data.content[*].id", contains(unread.intValue())));
		assertUnread(ali, 1);
	}

	@Test
	@DisplayName("FR-NTF-05 lig bitince üyenin listesinde LEAGUE_FINISHED bildirimi görünür")
	void ligBildirimi() throws Exception {
		Long leagueId = addLeague(ali, LOGIN, LOGIN.plusHours(1));
		clock.set(LOGIN.plusHours(1));
		finishLeague(leagueId).andExpect(status().isOk());

		list(ali, "").andExpect(jsonPath("$.data.content", hasSize(1)))
				.andExpect(jsonPath("$.data.content[0].type").value("LEAGUE_FINISHED"))
				.andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-21T11:00:00"));
		assertUnread(ali, 1);
	}

	// ---- Yardımcılar ----

	private Long add(Investor user, String title, String createdAt) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO notifications (user_id, type, title, body, is_read, created_at)
				VALUES (?, 'PRICE_ALERT', ?, 'Deneme metni', false, ?::timestamp) RETURNING id""", Long.class, user.userId(),
				title, createdAt);
	}

	private ResultActions list(Investor user, String query) throws Exception {
		return mockMvc.perform(withToken(get(NOTIFICATIONS + query), user.token())).andExpect(status().isOk());
	}

	private ResultActions markRead(Investor user, Long notificationId) throws Exception {
		return mockMvc.perform(withToken(put(NOTIFICATIONS + "/" + notificationId + "/read"), user.token()));
	}

	private ResultActions remove(Investor user, String path) throws Exception {
		return mockMvc.perform(withToken(delete(NOTIFICATIONS + path), user.token()));
	}

	private static void assertDeleted(ResultActions response) throws Exception {
		response.andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	private void assertUnread(Investor user, int expected) throws Exception {
		mockMvc.perform(withToken(get(NOTIFICATIONS + "/unread-count"), user.token())).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.count").value(expected));
		assertThat(count("notifications", "user_id = ? AND NOT is_read", user.userId())).isEqualTo(expected);
	}
}
