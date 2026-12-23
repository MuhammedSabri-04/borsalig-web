// P-8.7 – Lig kurma, listeleme, detay, düzenleme ve silme (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

// Testler 21 Ara 10:00'da (LOGIN) başlar, kurulan lig 11:00-12:00 arasındadır.
class LeagueControllerTest extends TradingIntegrationTest {

	private static final String LEAGUES = "/api/v1/leagues";
	private static final LocalDateTime START = LOGIN.plusHours(1);
	private static final LocalDateTime END = LOGIN.plusHours(2);

	private Investor ali;
	private Investor veli;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
	}

	// ---- Kurma ----

	@Test
	@DisplayName("FR-LGE-01 / FR-LGE-11 / INV-04 kurulan lig PENDING'dir, kuran OWNER'dır ve portföyü 50.000 ile açılır")
	void kurma() throws Exception {
		send(post(LEAGUES), ali, leagueJson("  Yılbaşı Ligi ", "50000", "2026-12-21T11:00:00", "2026-12-21T12:00:00",
				"CRYPTO", "BIST")).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.name").value("Yılbaşı Ligi"))
				.andExpect(jsonPath("$.data.status").value("PENDING"))
				.andExpect(jsonPath("$.data.startAt").value("2026-12-21T11:00:00"))
				.andExpect(jsonPath("$.data.endAt").value("2026-12-21T12:00:00"))
				.andExpect(jsonPath("$.data.startingBalance").value(50000.0))
				.andExpect(jsonPath("$.data.inviteCode").value(matchesPattern("[A-HJKMNP-Z2-9]{8}")))
				.andExpect(jsonPath("$.data.ownerId").value(ali.userId()))
				.andExpect(jsonPath("$.data.ownerName").value("Ali"))
				.andExpect(jsonPath("$.data.markets[*].code", contains("BIST", "CRYPTO")))
				.andExpect(jsonPath("$.data.members", hasSize(1)))
				.andExpect(jsonPath("$.data.members[0].userId").value(ali.userId()))
				.andExpect(jsonPath("$.data.members[0].displayName").value("Ali"))
				.andExpect(jsonPath("$.data.members[0].role").value("OWNER"))
				.andExpect(jsonPath("$.data.members[0].joinedAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.memberCount").value(1))
				.andExpect(jsonPath("$.data.myRole").value("OWNER"))
				.andExpect(jsonPath("$.data.leftAt").isEmpty());

		read("/api/v1/portfolios", ali).andExpect(jsonPath("$.data", hasSize(2)))
				.andExpect(jsonPath("$.data[1].leagueName").value("Yılbaşı Ligi"))
				.andExpect(jsonPath("$.data[1].leagueStatus").value("PENDING"))
				.andExpect(jsonPath("$.data[1].cashBalance").value(50000.0))
				.andExpect(jsonPath("$.data[1].totalValue").value(50000.0));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "name, ab, 50000, 2026-12-21T11:00:00, 2026-12-21T12:00:00, BIST",
			"startingBalance, Lig, 999.99, 2026-12-21T11:00:00, 2026-12-21T12:00:00, BIST",
			"startAt, Lig, 50000, 2026-12-21T10:00:00, 2026-12-21T12:00:00, BIST",
			"endAt, Lig, 50000, 2026-12-21T11:00:00, 2026-12-21T11:00:00, BIST",
			// Veritabanına sığmayan tarih: 500 değil 400.
			"endAt, Lig, 50000, 2026-12-21T11:00:00, +300000-01-01T00:00:00, BIST",
			"startAt, Lig, 50000, +300000-01-01T00:00:00, +300000-01-02T00:00:00, BIST" })
	@DisplayName("FR-LGE-02 / NFR-API-05 kurala uymayan alan 400 alır ve alanın adı döner")
	void gecersizAlan(String field, String name, String balance, String startAt, String endAt, String market)
			throws Exception {
		send(post(LEAGUES), ali, leagueJson(name, balance, startAt, endAt, market)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message", hasSize(1)))
				.andExpect(jsonPath("$.exception.message[0].field").value(field));
		assertNoLeague();
	}

	// Z kabul edilseydi lig, kullanıcının seçtiğinden 3 saat erken başlardı.
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "2026-12-21T11:00:00Z", "2026-12-21T11:00:00.000Z", "2026-12-21T11:00:00+03:00",
			"2026-12-21" })
	@DisplayName("FR-LGE-02 / NFR-API-08 saat dilimi içeren veya saati olmayan zaman 400 alır")
	void ofsetliZaman(String startAt) throws Exception {
		send(post(LEAGUES), ali, leagueJson("Lig", "50000", startAt, "2026-12-21T12:00:00", "BIST"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.exception.code").value("1002"));
		assertNoLeague();
	}

	@Test
	@DisplayName("FR-LGE-02 piyasasız istek 400, bilinmeyen piyasa 404, pasif piyasa 422 alır")
	void piyasalar() throws Exception {
		String passive = marketCode(addMarket("00:00", "00:00", false));

		createWithMarkets().andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("marketCodes"));
		// NUL karakteri sorguya gitseydi PostgreSQL reddeder, istek 500 dönerdi.
		for (String unknown : new String[] { "YOK", "bist", "", "BIST\\u0000" }) {
			createWithMarkets("BIST", unknown).andExpect(status().isNotFound())
					.andExpect(jsonPath("$.exception.code").value("1001"));
		}
		createWithMarkets("BIST", passive).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Pasif piyasa lige eklenemez"));
		assertNoLeague();
	}

	// ---- Liste ----

	@Test
	@DisplayName("FR-LGE-10 / NFR-API-04 mine kullanıcının liglerini yeniden eskiye verir, all hepsini; sayfalıdır")
	void liste() throws Exception {
		Long first = createLeague(ali, START, END, "BIST");
		Long second = createLeague(ali, START, END, "BIST");
		Long notMine = createLeague(veli, START, END, "BIST");
		joinLeague(second, veli);

		read(LEAGUES, ali).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].id", contains(second.intValue(), first.intValue())))
				.andExpect(jsonPath("$.data.content[0].name").value("Deneme Ligi"))
				.andExpect(jsonPath("$.data.content[0].status").value("PENDING"))
				.andExpect(jsonPath("$.data.content[0].startAt").value("2026-12-21T11:00:00"))
				.andExpect(jsonPath("$.data.content[0].endAt").value("2026-12-21T12:00:00"))
				.andExpect(jsonPath("$.data.content[0].startingBalance").value(50000.0))
				.andExpect(jsonPath("$.data.content[0].memberCount").value(2))
				.andExpect(jsonPath("$.data.content[1].memberCount").value(1))
				.andExpect(jsonPath("$.data.content[0].leftAt").isEmpty())
				// Davet kodu listede hiç yer almaz.
				.andExpect(jsonPath("$.data.content[0].inviteCode").doesNotExist());
		read(LEAGUES + "?scope=mine&size=1&page=1", ali)
				.andExpect(jsonPath("$.data.content[*].id", contains(first.intValue())))
				.andExpect(jsonPath("$.data.totalElements").value(2))
				.andExpect(jsonPath("$.data.totalPages").value(2));
		read(LEAGUES + "?scope=all&size=3", ali).andExpect(jsonPath("$.data.content[*].id",
				contains(notMine.intValue(), second.intValue(), first.intValue())));
		read(LEAGUES + "?scope=hepsi", ali).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("scope"));
	}

	@Test
	@DisplayName("FR-LGE-10 / FR-LGE-11 / FR-LGE-23 ayrılan üye sayıda ve üyelerde yer almaz, kendi listesinde leftAt ile kalır")
	void ayrilanUye() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		joinLeague(leagueId, veli);
		jdbcTemplate.update("UPDATE league_members SET left_at = ? WHERE league_id = ? AND user_id = ?", START, leagueId,
				veli.userId());

		read(LEAGUES, veli).andExpect(jsonPath("$.data.content[*].id", contains(leagueId.intValue())))
				.andExpect(jsonPath("$.data.content[0].memberCount").value(1))
				.andExpect(jsonPath("$.data.content[0].leftAt").value("2026-12-21T11:00:00"));
		read(LEAGUES, ali).andExpect(jsonPath("$.data.content[0].leftAt").isEmpty());
		detail(leagueId, veli).andExpect(jsonPath("$.data.members[*].userId", contains(ali.userId().intValue())))
				.andExpect(jsonPath("$.data.memberCount").value(1))
				.andExpect(jsonPath("$.data.myRole").value("MEMBER"))
				.andExpect(jsonPath("$.data.leftAt").value("2026-12-21T11:00:00"))
				.andExpect(jsonPath("$.data.inviteCode").isEmpty());
	}

	@Test
	@DisplayName("FR-LGE-10 üye olamayan İzleyicinin mine listesi boştur, all ile ligleri görür")
	void izleyici() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		Investor viewer = account(RoleName.VIEWER, "100.00");

		read(LEAGUES, viewer).andExpect(status().isOk()).andExpect(jsonPath("$.data.content", hasSize(0)))
				.andExpect(jsonPath("$.data.totalElements").value(0));
		read(LEAGUES + "?scope=all", viewer).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].id", hasItem(leagueId.intValue())));
	}

	// ---- Detay ----

	@Test
	@DisplayName("FR-LGE-11 davet kodunu sadece üye görür, üye olmayana kod ve rol boş döner; olmayan lig 404 alır")
	void davetKoduGorunurlugu() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");

		detail(leagueId, veli).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.inviteCode").isEmpty())
				.andExpect(jsonPath("$.data.myRole").isEmpty())
				.andExpect(jsonPath("$.data.ownerId").value(ali.userId()));
		joinLeague(leagueId, veli);
		detail(leagueId, veli).andExpect(jsonPath("$.data.inviteCode").isNotEmpty())
				.andExpect(jsonPath("$.data.myRole").value("MEMBER"))
				.andExpect(jsonPath("$.data.members[*].role", contains("OWNER", "MEMBER")));
		detail(999_999L, ali).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Lig bulunamadı"));
	}

	// Veritabanındaki durum hep PENDING'dir: bitiş görevi testte çalışmaz, cevaptaki durum saatten gelir.
	@Test
	@DisplayName("FR-LGE-25 liste ve detayda durum saate göre PENDING, ACTIVE ve FINISHED olur")
	void durum() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");

		assertStatus(leagueId, START.minusSeconds(1), "PENDING");
		assertStatus(leagueId, START, "ACTIVE");
		assertStatus(leagueId, END.minusSeconds(1), "ACTIVE");
		assertStatus(leagueId, END, "FINISHED");
	}

	// ---- Düzenleme ----

	@Test
	@DisplayName("FR-LGE-07 OWNER başlamamış ligin adını, tarihlerini ve piyasalarını değiştirir")
	void duzenleme() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST", "CRYPTO");

		send(put(LEAGUES + "/" + leagueId), ali, leagueJson("Yeni Ad", "null", "2026-12-23T09:30:00",
				"2026-12-30T18:00:00", "NASDAQ", "BIST")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("Yeni Ad"));

		detail(leagueId, ali).andExpect(jsonPath("$.data.name").value("Yeni Ad"))
				.andExpect(jsonPath("$.data.startAt").value("2026-12-23T09:30:00"))
				.andExpect(jsonPath("$.data.endAt").value("2026-12-30T18:00:00"))
				.andExpect(jsonPath("$.data.markets[*].code", contains("BIST", "NASDAQ")))
				.andExpect(jsonPath("$.data.startingBalance").value(50000.0));
	}

	@Test
	@DisplayName("FR-LGE-07 / FR-LGE-08 / INV-04 farklı bakiye 422, OWNER olmayan üye 403, başlamış lig 422 alır; lig değişmez")
	void duzenlenemez() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		joinLeague(leagueId, veli);

		update(leagueId, ali, "60000").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.code").value("1004"));
		update(leagueId, veli, "50000").andExpect(status().isForbidden())
				.andExpect(jsonPath("$.exception.code").value("1006"));
		clock.set(START);
		update(leagueId, ali, "50000").andExpect(status().isUnprocessableContent());
		update(999_999L, ali, "50000").andExpect(status().isNotFound());

		detail(leagueId, ali).andExpect(jsonPath("$.data.name").value("Deneme Ligi"))
				.andExpect(jsonPath("$.data.endAt").value("2026-12-21T12:00:00"));
	}

	@Test
	@DisplayName("FR-LGE-02 / FR-LGE-07 alan ve tarih kuralları düzenlemede de geçerlidir, 400 alan istek ligi değiştirmez")
	void duzenlemedeAlanKurallari() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		String url = LEAGUES + "/" + leagueId;

		send(put(url), ali, leagueJson("Yeni Ad", "null", "2026-12-23T10:00:00Z", "2026-12-24T10:00:00", "BIST"))
				.andExpect(status().isBadRequest());
		send(put(url), ali, leagueJson("Yeni Ad", "null", "2026-12-23T10:00:00", "2026-12-24T10:00:00Z", "BIST"))
				.andExpect(status().isBadRequest());
		send(put(url), ali, leagueJson("Yeni Ad", "null", "2026-12-21T10:00:00", "2026-12-24T10:00:00", "BIST"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.exception.message[0].field").value("startAt"));

		detail(leagueId, ali).andExpect(jsonPath("$.data.name").value("Deneme Ligi"))
				.andExpect(jsonPath("$.data.startAt").value("2026-12-21T11:00:00"));
	}

	// ---- Silme ----

	// Başlamamış lige verilen emir REJECTED olarak saklanır (FR-TRD-14), ligle birlikte o da silinir.
	@Test
	@DisplayName("FR-LGE-21 OWNER başlamamış ligi siler: üyelikler ve lig portföyleri de gider, kişisel portföyler kalır")
	void silme() throws Exception {
		Long marketId = addMarket("00:00", "00:00", true);
		Long leagueId = createLeague(ali, START, END, marketCode(marketId));
		Long portfolioId = joinLeague(leagueId, veli);
		order(veli, portfolioId, OrderSide.BUY, addInstrument(marketId, addSector()), 1)
				.andExpect(status().isUnprocessableContent());

		send(delete(LEAGUES + "/" + leagueId), ali).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true));

		detail(leagueId, ali).andExpect(status().isNotFound());
		assertThat(count("league_members", "league_id = ?", leagueId)).isZero();
		assertThat(count("portfolios", "league_id = ?", leagueId)).isZero();
		assertThat(count("orders", "portfolio_id = ?", portfolioId)).isZero();
		read("/api/v1/portfolios", veli).andExpect(jsonPath("$.data[*].id", contains(veli.portfolioId().intValue())));
	}

	@Test
	@DisplayName("FR-LGE-21 OWNER olmayan 403, başlamış veya bitmiş lig 422 alır; lig silinmez")
	void silinemez() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		joinLeague(leagueId, veli);

		send(delete(LEAGUES + "/" + leagueId), veli).andExpect(status().isForbidden());
		for (LocalDateTime now : new LocalDateTime[] { START, END }) {
			clock.set(now);
			send(delete(LEAGUES + "/" + leagueId), ali).andExpect(status().isUnprocessableContent());
		}
		detail(leagueId, ali).andExpect(status().isOk()).andExpect(jsonPath("$.data.memberCount").value(2));
	}

	// ---- Yardımcılar ----

	private ResultActions send(MockHttpServletRequestBuilder request,
			Investor user) throws Exception {
		return mockMvc.perform(withToken(request, user.token()));
	}

	private ResultActions send(MockHttpServletRequestBuilder request,
			Investor user, String json) throws Exception {
		return send(withBody(request, json), user);
	}

	private ResultActions read(String path, Investor user) throws Exception {
		return send(get(path), user);
	}

	private ResultActions detail(Long leagueId, Investor user) throws Exception {
		return read(LEAGUES + "/" + leagueId, user);
	}

	private ResultActions createWithMarkets(String... codes) throws Exception {
		return send(post(LEAGUES), ali, leagueJson("Lig", "50000", START.toString(), END.toString(), codes));
	}

	private ResultActions update(Long leagueId, Investor user, String startingBalance) throws Exception {
		return send(put(LEAGUES + "/" + leagueId), user, leagueJson("Yeni Ad", startingBalance, "2026-12-23T10:00:00",
				"2026-12-24T10:00:00", "BIST"));
	}

	private void assertStatus(Long leagueId, LocalDateTime now, String status) throws Exception {
		clock.set(now);
		detail(leagueId, ali).andExpect(jsonPath("$.data.status").value(status));
		read(LEAGUES, ali).andExpect(jsonPath("$.data.content[0].status").value(status));
	}

	private void assertNoLeague() {
		assertThat(count("leagues", "owner_id = ?", ali.userId())).isZero();
		assertThat(count("portfolios", "user_id = ?", ali.userId())).isEqualTo(1);
	}

	private String marketCode(Long marketId) {
		return jdbcTemplate.queryForObject("SELECT code FROM markets WHERE id = ?", String.class, marketId);
	}
}
