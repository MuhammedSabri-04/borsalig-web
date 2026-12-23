// P-8.7 – Lig kurma, listeleme, detay, düzenleme, silme, katılma, üye çıkarma ve ayrılma (API üzerinden, gerçek PostgreSQL ile)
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
import java.util.Locale;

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
		join(veli, inviteCode(second)).andExpect(status().isOk());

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
		Long leagueId = leagueWithVeli("BIST");
		clock.set(START);
		leave(veli, leagueId).andExpect(status().isOk());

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
		join(veli, inviteCode(leagueId)).andExpect(status().isOk());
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
		Long leagueId = leagueWithVeli("BIST");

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
		Long leagueId = leagueWithVeli(marketCode(marketId));
		Long portfolioId = leaguePortfolio(veli, leagueId);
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
		Long leagueId = leagueWithVeli("BIST");

		send(delete(LEAGUES + "/" + leagueId), veli).andExpect(status().isForbidden());
		for (LocalDateTime now : new LocalDateTime[] { START, END }) {
			clock.set(now);
			send(delete(LEAGUES + "/" + leagueId), ali).andExpect(status().isUnprocessableContent());
		}
		detail(leagueId, ali).andExpect(status().isOk()).andExpect(jsonPath("$.data.memberCount").value(2));
	}

	// ---- Katılma ----

	@Test
	@DisplayName("FR-LGE-03 / INV-04 davet koduyla katılan MEMBER olur, 50.000 nakitli ve pozisyonsuz portföyü açılır")
	void katilma() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");
		clock.set(LOGIN.plusMinutes(5));

		// Mesajdan kopyalanmış gibi: küçük harf, önünde boşluk, sonunda satır sonu.
		join(veli, " " + inviteCode(leagueId).toLowerCase(Locale.ROOT) + "\\n").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(leagueId))
				.andExpect(jsonPath("$.data.myRole").value("MEMBER"))
				.andExpect(jsonPath("$.data.inviteCode").value(inviteCode(leagueId)))
				.andExpect(jsonPath("$.data.memberCount").value(2))
				.andExpect(jsonPath("$.data.members[*].userId",
						contains(ali.userId().intValue(), veli.userId().intValue())))
				.andExpect(jsonPath("$.data.members[1].displayName").value("Ali"))
				.andExpect(jsonPath("$.data.members[1].joinedAt").value("2026-12-21T10:05:00"));

		read("/api/v1/portfolios?leagueId=" + leagueId, veli).andExpect(jsonPath("$.data", hasSize(1)))
				.andExpect(jsonPath("$.data[0].cashBalance").value(50000.0))
				.andExpect(jsonPath("$.data[0].totalValue").value(50000.0));
		assertThat(count("holdings", "portfolio_id = ?", leaguePortfolio(veli, leagueId))).isZero();
	}

	@Test
	@DisplayName("FR-LGE-04 / NFR-API-05 hiçbir lige ait olmayan kod 404, boş kod 400 alır")
	void gecersizKod() throws Exception {
		String code = inviteCode(createLeague(ali, START, END, "BIST"));

		for (String unknown : new String[] { code.substring(1), code + "A", "00000000", "%", "şifre", "\\ud800" }) {
			join(veli, unknown).andExpect(status().isNotFound()).andExpect(jsonPath("$.exception.code").value("1001"));
		}
		for (String invalid : new String[] { "", "   ", code + "\\u0000" }) {
			join(veli, invalid).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.exception.message[0].field").value("inviteCode"));
		}
	}

	@Test
	@DisplayName("FR-LGE-05 başlamış ve bitmiş lige katılma 422 alır, üye ve portföy oluşmaz")
	void baslamisLigeKatilma() throws Exception {
		Long leagueId = createLeague(ali, START, END, "BIST");

		for (LocalDateTime now : new LocalDateTime[] { START, END }) {
			clock.set(now);
			join(veli, inviteCode(leagueId)).andExpect(status().isUnprocessableContent())
					.andExpect(jsonPath("$.exception.code").value("1004"));
		}
		assertMembers(leagueId, 1);
	}

	@Test
	@DisplayName("FR-LGE-06 zaten üye olan ve OWNER yeniden katılınca 409 alır, tek üyelik ve tek portföy kalır")
	void ikinciKatilma() throws Exception {
		Long leagueId = leagueWithVeli("BIST");

		for (Investor member : new Investor[] { ali, veli }) {
			join(member, inviteCode(leagueId)).andExpect(status().isConflict())
					.andExpect(jsonPath("$.exception.code").value("1003"))
					.andExpect(jsonPath("$.exception.message").value("Zaten bu ligin üyesisiniz"));
		}
		assertMembers(leagueId, 2);
	}

	// ---- Üye çıkarma ----

	@Test
	@DisplayName("FR-LGE-09 çıkarılan üyenin üyeliği ve portföyü silinir, eski kod 404 verir, yeni kodla geri dönebilir")
	void uyeCikarma() throws Exception {
		Long marketId = addMarket("00:00", "00:00", true);
		Long leagueId = leagueWithVeli(marketCode(marketId));
		String oldCode = inviteCode(leagueId);
		// Başlamamış ligdeki emir REJECTED olarak saklanır, portföyle birlikte o da silinir.
		order(veli, leaguePortfolio(veli, leagueId), OrderSide.BUY, addInstrument(marketId, addSector()), 1)
				.andExpect(status().isUnprocessableContent());

		remove(ali, leagueId, veli.userId()).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		assertMembers(leagueId, 1);
		read(LEAGUES, veli).andExpect(jsonPath("$.data.content", hasSize(0)));
		read("/api/v1/portfolios", veli).andExpect(jsonPath("$.data[*].id", contains(veli.portfolioId().intValue())));
		join(veli, oldCode).andExpect(status().isNotFound());
		join(veli, inviteCode(leagueId)).andExpect(status().isOk());
		assertMembers(leagueId, 2);
	}

	@Test
	@DisplayName("FR-LGE-09 OWNER kendini çıkaramaz (422), üye olmayan 404, OWNER olmayan 403, başlamış lig 422; kod değişmez")
	void uyeCikarilamaz() throws Exception {
		Long leagueId = leagueWithVeli("BIST");
		String code = inviteCode(leagueId);
		Investor other = investor("100.00");

		remove(ali, leagueId, ali.userId()).andExpect(status().isUnprocessableContent());
		remove(ali, leagueId, other.userId()).andExpect(status().isNotFound());
		remove(ali, 999_999L, veli.userId()).andExpect(status().isNotFound());
		remove(veli, leagueId, ali.userId()).andExpect(status().isForbidden());
		remove(other, leagueId, veli.userId()).andExpect(status().isForbidden());
		clock.set(START);
		remove(ali, leagueId, veli.userId()).andExpect(status().isUnprocessableContent());

		assertMembers(leagueId, 2);
		assertThat(inviteCode(leagueId)).isEqualTo(code);
	}

	// ---- Ayrılma ----

	@Test
	@DisplayName("FR-LGE-22 başlamamış ligden ayrılınca üyelik ve portföy silinir, aynı kodla yeniden katılabilir")
	void baslamamisLigdenAyrilma() throws Exception {
		Long leagueId = leagueWithVeli("BIST");
		String code = inviteCode(leagueId);

		leave(veli, leagueId).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		assertMembers(leagueId, 1);
		read(LEAGUES, veli).andExpect(jsonPath("$.data.content", hasSize(0)));
		leave(veli, leagueId).andExpect(status().isNotFound());
		join(veli, code).andExpect(status().isOk());
		assertMembers(leagueId, 2);
	}

	// Alım: 5 adet, fiyat 100 → tutar 500 + komisyon 1,00 = bloke 501,00.
	@Test
	@DisplayName("FR-LGE-23 / INV-01 / INV-06 süren ligden ayrılınca bekleyen emir iptal olur, portföy okunur, emir ve katılma 422")
	void surenLigdenAyrilma() throws Exception {
		Long marketId = addMarket("13:00", "18:00", true);
		Long instrumentId = addInstrument(marketId, addSector());
		Long leagueId = leagueWithVeli(marketCode(marketId));
		Long portfolioId = leaguePortfolio(veli, leagueId);
		clock.set(START);
		Long orderId = orderId(order(veli, portfolioId, OrderSide.BUY, instrumentId, 5).andExpect(status().isOk()));
		Long aliOrder = orderId(order(ali, leaguePortfolio(ali, leagueId), OrderSide.BUY, instrumentId, 5));
		assertThat(reservedCash(portfolioId)).isEqualTo("501.00");

		leave(veli, leagueId).andExpect(status().isOk());

		assertThat(count("orders", "id = ? AND status = 'CANCELLED'", orderId)).isEqualTo(1);
		assertThat(count("orders", "id = ? AND status = 'PENDING'", aliOrder)).isEqualTo(1);
		assertThat(cash(portfolioId)).isEqualTo("50000.00");
		assertThat(reservedCash(portfolioId)).isEqualTo("0.00");
		assertInvariants(portfolioId);
		read("/api/v1/portfolios?leagueId=" + leagueId, veli)
				.andExpect(jsonPath("$.data[0].leftAt").value("2026-12-21T11:00:00"))
				.andExpect(jsonPath("$.data[0].leagueStatus").value("ACTIVE"));
		read("/api/v1/portfolios/" + portfolioId, veli).andExpect(status().isOk());
		order(veli, portfolioId, OrderSide.BUY, instrumentId, 1).andExpect(status().isUnprocessableContent());
		join(veli, inviteCode(leagueId)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Lig başladı, artık katılamazsınız"));
		leave(veli, leagueId).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("FR-LGE-24 OWNER 422, biten ligin üyesi 422, üye olmayan ve olmayan lig 404 alır")
	void ayrilamaz() throws Exception {
		Long leagueId = leagueWithVeli("BIST");

		leave(ali, leagueId).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Ligi kuran ayrılamaz, ligi silebilirsiniz"));
		leave(investor("100.00"), leagueId).andExpect(status().isNotFound());
		leave(veli, 999_999L).andExpect(status().isNotFound());
		clock.set(END);
		leave(veli, leagueId).andExpect(status().isUnprocessableContent());
		assertMembers(leagueId, 2);
	}

	// ---- Yardımcılar ----

	// Ali'nin kurduğu, Veli'nin davet koduyla katıldığı lig.
	private Long leagueWithVeli(String... marketCodes) throws Exception {
		Long leagueId = createLeague(ali, START, END, marketCodes);
		join(veli, inviteCode(leagueId)).andExpect(status().isOk());
		return leagueId;
	}

	private ResultActions remove(Investor user, Long leagueId, Long memberUserId) throws Exception {
		return send(delete(LEAGUES + "/" + leagueId + "/members/" + memberUserId), user);
	}

	private void assertMembers(Long leagueId, int expected) {
		assertThat(count("league_members", "league_id = ? AND left_at IS NULL", leagueId)).isEqualTo(expected);
		assertThat(count("portfolios", "league_id = ?", leagueId)).isEqualTo(expected);
	}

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
