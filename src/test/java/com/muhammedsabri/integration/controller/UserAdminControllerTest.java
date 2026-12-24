// P-10.6 – Kullanıcı yönetimi adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PriceAlertRepository;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IUserAdminService;
import com.muhammedsabri.support.TradingIntegrationTest;

class UserAdminControllerTest extends TradingIntegrationTest {

	private static final String USERS = "/api/v1/admin/users";
	private static final String ME = "/api/v1/users/me";
	private static final String HISTORY = "Emri, lig üyeliği veya duyurusu olan kullanıcı silinemez, pasifleştirebilirsiniz";

	@Autowired
	private IUserAdminService userAdminService;
	@Autowired
	private INotificationService notificationService;
	@Autowired
	private PriceAlertRepository priceAlertRepository;

	private Investor admin;
	private Investor ali;
	private List<Long> suspendedAdmins = List.of();

	@BeforeEach
	void setUp() throws Exception {
		admin = account(RoleName.ADMIN, "100.00");
		ali = investor("100000.00");
	}

	// Roller ve Admin'ler bütün testlerin ortak verisi: her testten sonra eski hâline döner.
	@AfterEach
	void restore() {
		suspendedAdmins.forEach(id -> jdbcTemplate.update("UPDATE users SET active = true WHERE id = ?", id));
		jdbcTemplate.update("""
				DELETE FROM role_permissions
				WHERE role_id = (SELECT id FROM roles WHERE name = 'MARKET_MANAGER')
				  AND permission_id = (SELECT id FROM permissions WHERE code = 'USER_UPDATE')""");
	}

	// ---- Arama ve detay ----

	@Test
	@DisplayName("FR-USR-01 / NFR-SEC-01 arama e-postada ve adda çalışır, yeniden eskiye döner; cevapta şifre yoktur")
	void arama() throws Exception {
		String code = newCode();
		rename(ali, "Işıl ÇAĞRI " + code);
		Investor veli = account(RoleName.VIEWER, "100.00");
		jdbcTemplate.update("UPDATE users SET email = ? WHERE id = ?", code.toLowerCase() + ".cagri@test.local",
				veli.userId());

		search("?q=" + code).andExpect(jsonPath("$.data.totalElements").value(2))
				.andExpect(jsonPath("$.data.content[*].id",
						contains(veli.userId().intValue(), ali.userId().intValue())))
				.andExpect(jsonPath("$.data.content[1].displayName").value("Işıl ÇAĞRI " + code))
				.andExpect(jsonPath("$.data.content[1].role").value("INVESTOR"))
				.andExpect(jsonPath("$.data.content[1].active").value(true))
				.andExpect(jsonPath("$.data.content[1].createdAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.content[0].email").value(code.toLowerCase() + ".cagri@test.local"))
				.andExpect(content().string(not(containsString("$2"))))
				.andExpect(content().string(not(containsString("assword"))));
		search("?q=" + code + "&page=1&size=1").andExpect(jsonPath("$.data.totalPages").value(2))
				.andExpect(jsonPath("$.data.content[*].id", contains(ali.userId().intValue())));
		// Türkçe harflerin büyüğü küçüğü aynı sayılır, % joker değildir.
		mockMvc.perform(withToken(get(USERS).param("q", "ışil çağri " + code.toLowerCase()), admin.token()))
				.andExpect(jsonPath("$.data.content[*].id", contains(ali.userId().intValue())));
		mockMvc.perform(withToken(get(USERS).param("q", code + "%"), admin.token()))
				.andExpect(jsonPath("$.data.content", hasSize(0)));
	}

	@Test
	@DisplayName("FR-USR-01 role göre süzer, boş rol süzmez, bilinmeyen rol role alanıyla 400 alır")
	void roleGoreSuzme() throws Exception {
		String code = newCode();
		rename(ali, code);
		Investor viewer = account(RoleName.VIEWER, "100.00");
		rename(viewer, code);

		search("?role=VIEWER&q=" + code).andExpect(jsonPath("$.data.content[*].id", contains(viewer.userId().intValue())));
		search("?role=VIEWER").andExpect(jsonPath("$.data.content[*].role", everyItem(is("VIEWER"))));
		search("?role=&q=" + code).andExpect(jsonPath("$.data.totalElements").value(2));

		mockMvc.perform(withToken(get(USERS + "?role=ROOT"), admin.token())).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message[0].field").value("role"));
		mockMvc.perform(withToken(get(USERS).param("q", "a\u0000"), admin.token())).andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("FR-USR-02 / NFR-SEC-01 kullanıcı detayı döner, olmayan kullanıcı 404")
	void detay() throws Exception {
		detail(ali.userId()).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(ali.userId()))
				.andExpect(jsonPath("$.data.role").value("INVESTOR"))
				.andExpect(content().string(not(containsString("assword"))));
		detail(-1L).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Kullanıcı bulunamadı"));
	}

	// ---- Ekleme ----

	@ParameterizedTest(name = "{0}")
	@EnumSource(RoleName.class)
	@DisplayName("FR-USR-03 / FR-PRT-01 Admin her rolle kullanıcı açar: giriş yapabilir ve 100.000 nakitli portföyü vardır")
	void ekleme(RoleName role) throws Exception {
		String email = newEmail();

		Long userId = orderId(create(email.toUpperCase(), PASSWORD, " Yeni Kullanıcı ", role.name())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.email").value(email))
				.andExpect(jsonPath("$.data.displayName").value("Yeni Kullanıcı"))
				.andExpect(jsonPath("$.data.role").value(role.name()))
				.andExpect(jsonPath("$.data.active").value(true))
				.andExpect(content().string(not(containsString("assword")))));

		assertThat(count("portfolios", "user_id = ? AND league_id IS NULL AND cash_balance = 100000", userId)).isEqualTo(1);
		mockMvc.perform(login(email, PASSWORD)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.user.role").value(role.name()));
	}

	@Test
	@DisplayName("FR-USR-03 kayıtlı e-posta 409, bilinmeyen rol 404 alır ve kullanıcı oluşmaz")
	void eklenemeyen() throws Exception {
		String email = newEmail();
		create(email, PASSWORD, "Ali", "ROOT").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Rol bulunamadı"));
		assertThat(count("users", "email = ?", email)).isZero();

		create(email, PASSWORD, "Ali", "VIEWER").andExpect(status().isOk());
		create(email, PASSWORD, "Ali", "VIEWER").andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.message").value("Bu e-posta kayıtlı"));
	}

	static Stream<Arguments> gecersizAlanlar() {
		return Stream.of(Arguments.of("email", "ali", PASSWORD, "Ali", "VIEWER"),
				Arguments.of("password", "a@x.com", "1234567", "Ali", "VIEWER"),
				Arguments.of("displayName", "a@x.com", PASSWORD, " ", "VIEWER"),
				Arguments.of("role", "a@x.com", PASSWORD, "Ali", ""));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("gecersizAlanlar")
	@DisplayName("FR-USR-03 / FR-AUTH-04 / NFR-API-05 kural dışı alan 400 alır ve adı cevapta döner")
	void gecersizAlan(String field, String email, String password, String displayName, String role) throws Exception {
		create(email, password, displayName, role).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message", hasSize(1)))
				.andExpect(jsonPath("$.exception.message[0].field").value(field));
	}

	// ---- Rol ve aktiflik ----

	@Test
	@DisplayName("FR-USR-04 / FR-USR-05 olmayan rol ve olmayan kullanıcı 404, boş gövde 400")
	void degistirilemeyen() throws Exception {
		changeRole(admin, ali.userId(), "ROOT").andExpect(status().isNotFound());
		changeRole(admin, -1L, "VIEWER").andExpect(status().isNotFound());
		setActive(admin, -1L, "false").andExpect(status().isNotFound());
		setActive(admin, ali.userId(), "null").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("active"));
		assertThat(count("users", "id = ? AND active", ali.userId())).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-USR-05 / FR-AUTH-07 / FR-AUTH-11 pasif kullanıcının token'ı ve girişi 401, aktif olunca giriş 200; kayıtları durur")
	void pasiflestirme() throws Exception {
		Long instrumentId = openInstrument();
		order(ali, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());

		setActive(admin, ali.userId(), "false").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.active").value(false));
		me(ali).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.exception.code").value("1007"));
		mockMvc.perform(login(email(ali), PASSWORD)).andExpect(status().isUnauthorized());

		// Aynı isteğin tekrarı hata vermez.
		setActive(admin, ali.userId(), "false").andExpect(status().isOk());
		setActive(admin, ali.userId(), "true").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.active").value(true));
		mockMvc.perform(login(email(ali), PASSWORD)).andExpect(status().isOk());
		assertThat(cash(ali.portfolioId())).isEqualTo("98998.00");
		assertThat(count("orders", "portfolio_id = ?", ali.portfolioId())).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-USR-06 / FR-USR-07 Admin kendi rolünü, aktifliğini değiştiremez ve kendini silemez, 422")
	void kendiHesabi() throws Exception {
		for (ResultActions response : List.of(changeRole(admin, admin.userId(), "VIEWER"),
				setActive(admin, admin.userId(), "false"), remove(admin, admin.userId()))) {
			response.andExpect(status().isUnprocessableContent())
					.andExpect(jsonPath("$.exception.message").value("Kendi hesabınızda bu işlemi yapamazsınız"));
		}
		me(admin).andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("ADMIN"));
	}

	@Test
	@DisplayName("FR-USR-06 / S16 USER_UPDATE verilen Piyasa Yöneticisi tek aktif Admin'i pasifleştiremez, rolünü değiştiremez")
	void sonAdminBaskaRolden() throws Exception {
		Investor manager = account(RoleName.MARKET_MANAGER, "100.00");
		jdbcTemplate.update("""
				INSERT INTO role_permissions (role_id, permission_id)
				SELECT r.id, p.id FROM roles r, permissions p WHERE r.name = 'MARKET_MANAGER' AND p.code = 'USER_UPDATE'""");
		suspendOtherAdmins(admin);

		for (ResultActions response : List.of(setActive(manager, admin.userId(), "false"),
				changeRole(manager, admin.userId(), "VIEWER"))) {
			response.andExpect(status().isUnprocessableContent())
					.andExpect(jsonPath("$.exception.message").value("Sistemde en az bir aktif Admin kalmalı"));
		}
		me(admin).andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("ADMIN"));
	}

	@Test
	@DisplayName("FR-USR-06 / S16 aynı anda birbirini pasifleştiren iki Admin'den ikincisi 422 alır, biri aktif kalır")
	void ikiAdminAyniAnda() throws Exception {
		Investor second = account(RoleName.ADMIN, "100.00");
		suspendOtherAdmins(admin, second);

		late(() -> userAdminService.setActive(admin.userId(), second.userId(), new DtoUserActiveIU(false)),
				() -> setActive(second, admin.userId(), "false")).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Sistemde en az bir aktif Admin kalmalı"));

		assertThat(count("users", "id = ? AND active", admin.userId())).isEqualTo(1);
		assertThat(count("users", "id = ? AND NOT active", second.userId())).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-USR-05 / FR-AUTH-13 kullanıcı adını değiştirirken pasifleştirilirse pasif kalır, yeni adı da yazılır")
	void adDegisirkenPasiflestirme() throws Exception {
		late(() -> userAdminService.setActive(admin.userId(), ali.userId(), new DtoUserActiveIU(false)),
				() -> mockMvc.perform(withToken(withBody(put(ME), "{\"displayName\": \"Yeni Ad\"}"), ali.token())))
				.andExpect(status().isOk());

		detail(ali.userId()).andExpect(jsonPath("$.data.active").value(false))
				.andExpect(jsonPath("$.data.displayName").value("Yeni Ad"));
	}

	// ---- Silme ----

	@Test
	@DisplayName("FR-USR-07 geçmişi olmayan kullanıcı izleme listesi, alarmı ve bildirimiyle silinir; token'ı 401 alır")
	void silme() throws Exception {
		Long instrumentId = openInstrument();
		addWatchlist(ali, instrumentId);
		addAlert(ali, instrumentId);
		notificationService.notify(userRepository.getReferenceById(ali.userId()), NotificationType.PRICE_ALERT, "Başlık",
				"Metin");

		remove(admin, ali.userId()).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		detail(ali.userId()).andExpect(status().isNotFound());
		me(ali).andExpect(status().isUnauthorized());
		for (String table : List.of("portfolios", "watchlists", "price_alerts", "notifications")) {
			assertThat(count(table, "user_id = ?", ali.userId())).as(table).isZero();
		}
		assertThat(count("instruments", "id = ?", instrumentId)).isEqualTo(1);
		remove(admin, ali.userId()).andExpect(status().isNotFound());
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "FILLED", "REJECTED", "CANCELLED" })
	@DisplayName("FR-USR-07 emri olan kullanıcı emrin durumu ne olursa olsun silinemez, 422; kayıtları durur")
	void emriOlanSilinemez(String orderStatus) throws Exception {
		switch (orderStatus) {
			case "FILLED" -> order(ali, OrderSide.BUY, openInstrument(), 1);
			case "REJECTED" -> order(ali, OrderSide.SELL, openInstrument(), 1);
			default -> {
				Long closed = addInstrument(addMarket("11:00", "18:00", true), addSector());
				cancel(ali, orderId(order(ali, OrderSide.BUY, closed, 1)));
			}
		}

		assertHasHistory(ali);

		assertThat(count("orders", "portfolio_id = ? AND status = ?", ali.portfolioId(), orderStatus)).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-USR-07 lig üyeliği veya duyurusu olan kullanıcı silinemez, 422; kayıtları durur")
	void ligiVeyaDuyurusuOlanSilinemez() throws Exception {
		Investor owner = investor("100.00");
		Long leagueId = addLeague(owner, LOGIN, LOGIN.plusDays(1));
		joinLeague(leagueId, ali);
		addAlert(ali, openInstrument());
		Investor author = account(RoleName.MARKET_MANAGER, "100.00");
		jdbcTemplate.update("INSERT INTO announcements (author_id, title, body, published_at) VALUES (?, 'Başlık', 'Metin', ?)",
				author.userId(), LOGIN);

		for (Investor user : List.of(owner, ali, author)) {
			assertHasHistory(user);
		}
		assertThat(count("league_members", "league_id = ?", leagueId)).isEqualTo(2);
		assertThat(count("price_alerts", "user_id = ?", ali.userId())).isEqualTo(1);
		assertThat(count("announcements", "author_id = ?", author.userId())).isEqualTo(1);
	}

	// Fiyat adımı alarmı kilitler, sonra bildirimi yazarken kullanıcı satırına bakar. Silme tam arada gelir.
	@Test
	@DisplayName("FR-USR-07 / FR-ALR-03 alarmı o anda tetiklenen kullanıcı silinirken fiyat adımı da silme de tamamlanır")
	void tetiklenirkenSilme() throws Exception {
		Long instrumentId = openInstrument();
		addAlert(ali, instrumentId);
		setPrice(instrumentId, "111");

		late(() -> priceAlertRepository.lockTriggered(List.of(instrumentId)), () -> remove(admin, ali.userId()),
				() -> notificationService.notify(userRepository.getReferenceById(ali.userId()), NotificationType.PRICE_ALERT,
						"Başlık", "Metin"))
				.andExpect(status().isOk());

		assertThat(count("users", "id = ?", ali.userId())).isZero();
	}

	// ---- Yardımcılar ----

	private void assertHasHistory(Investor user) throws Exception {
		remove(admin, user.userId()).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.code").value("1004"))
				.andExpect(jsonPath("$.exception.message").value(HISTORY));
		assertThat(count("users", "id = ?", user.userId())).isEqualTo(1);
		assertThat(count("portfolios", "id = ?", user.portfolioId())).isEqualTo(1);
	}

	// Diğer testlerin Admin'lerini geçici olarak pasifleştirir, sadece verilenler aktif kalır.
	private void suspendOtherAdmins(Investor... remaining) {
		List<Long> keep = Stream.of(remaining).map(Investor::userId).toList();
		suspendedAdmins = jdbcTemplate.queryForList("""
				SELECT u.id FROM users u JOIN roles r ON r.id = u.role_id WHERE r.name = 'ADMIN' AND u.active""", Long.class)
				.stream().filter(id -> !keep.contains(id)).toList();
		suspendedAdmins.forEach(id -> jdbcTemplate.update("UPDATE users SET active = false WHERE id = ?", id));
	}

	private Long openInstrument() {
		return addInstrument(addMarket("00:00", "00:00", true), addSector());
	}

	private void addWatchlist(Investor owner, Long instrumentId) {
		jdbcTemplate.update("""
				WITH list AS (INSERT INTO watchlists (user_id, name) VALUES (?, 'Favoriler') RETURNING id)
				INSERT INTO watchlist_items (watchlist_id, instrument_id) SELECT id, ? FROM list""", owner.userId(),
				instrumentId);
	}

	private void addAlert(Investor owner, Long instrumentId) {
		jdbcTemplate.update("""
				INSERT INTO price_alerts (user_id, instrument_id, condition, target_price, created_at)
				VALUES (?, ?, 'ABOVE', 110, ?)""", owner.userId(), instrumentId, LOGIN);
	}

	private void rename(Investor user, String displayName) {
		jdbcTemplate.update("UPDATE users SET display_name = ? WHERE id = ?", displayName, user.userId());
	}

	private String email(Investor user) {
		return jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, user.userId());
	}

	private ResultActions me(Investor user) throws Exception {
		return mockMvc.perform(withToken(get(ME), user.token()));
	}

	private ResultActions search(String query) throws Exception {
		return mockMvc.perform(withToken(get(USERS + query), admin.token())).andExpect(status().isOk());
	}

	private ResultActions detail(Long userId) throws Exception {
		return mockMvc.perform(withToken(get(USERS + "/" + userId), admin.token()));
	}

	private ResultActions create(String email, String password, String displayName, String role) throws Exception {
		return mockMvc.perform(withToken(withBody(post(USERS), """
				{"email": "%s", "password": "%s", "displayName": "%s", "role": "%s"}"""
				.formatted(email, password, displayName, role)), admin.token()));
	}

	private ResultActions changeRole(Investor by, Long userId, String role) throws Exception {
		return mockMvc.perform(withToken(
				withBody(put(USERS + "/" + userId + "/role"), "{\"role\": \"" + role + "\"}"), by.token()));
	}

	private ResultActions setActive(Investor by, Long userId, String active) throws Exception {
		return mockMvc.perform(
				withToken(withBody(put(USERS + "/" + userId + "/active"), "{\"active\": " + active + "}"), by.token()));
	}

	private ResultActions remove(Investor by, Long userId) throws Exception {
		return mockMvc.perform(withToken(delete(USERS + "/" + userId), by.token()));
	}
}
