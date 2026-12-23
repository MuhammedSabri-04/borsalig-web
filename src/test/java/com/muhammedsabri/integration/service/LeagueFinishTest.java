// P-8.7 – Lig bitişi: kazanan, sabitlenen sıralama, bekleyen emirler ve bildirimler (gerçek PostgreSQL ile)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.service.ILeagueFinishService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Ligi Veli kurar, Ali katılır; başlangıç bakiyesi 50.000. Lig 11:00-16:00, piyasa 11:00-13:00, fiyat 100.
// Ali 11:00'de 100 adet alır: tutar 10.000, komisyon 20, nakit 39.980. Fiyat 101,20 olunca Ali 50.100 ile 1. sıradadır.
class LeagueFinishTest extends TradingIntegrationTest {

	private static final LocalDateTime START = LOGIN.plusHours(1);
	private static final LocalDateTime END = LOGIN.plusHours(6);

	@Autowired
	private ILeagueFinishService leagueFinishService;

	private Investor ali;
	private Investor veli;
	private String marketCode;
	private Long instrumentId;
	private Long leagueId;
	private Long aliPortfolio;

	@BeforeEach
	void setUp() throws Exception {
		ali = named("Ali Kazanan");
		veli = named("Veli Kurucu");
		Long marketId = addMarket("11:00", "13:00", true);
		marketCode = jdbcTemplate.queryForObject("SELECT code FROM markets WHERE id = ?", String.class, marketId);
		instrumentId = addInstrument(marketId, addSector());
		leagueId = createLeague(veli, START, END, marketCode);
		join(ali, inviteCode(leagueId)).andExpect(status().isOk());
		aliPortfolio = leaguePortfolio(ali, leagueId);
		clock.set(START);
		order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 100).andExpect(status().isOk());
		setPrice(instrumentId, "101.20");
	}

	@Test
	@DisplayName("FR-LGE-15 / FR-LGE-16 / INV-05 süresi dolan lig biter; sonra fiyat değişse de sıralama sabittir, portföy canlıdır")
	void bitis() throws Exception {
		Long later = createLeague(veli, END.minusHours(1), END.plusSeconds(1), marketCode);
		clock.set(END);

		leagueFinishService.finishDue();

		assertThat(league(leagueId)).containsEntry("status", "FINISHED").containsEntry("winner_id", ali.userId());
		assertThat(finalValue(ali)).isEqualTo("50100.00");
		assertThat(finalValue(veli)).isEqualTo("50000.00");
		// Bir saniye sonra bitecek lige dokunulmaz.
		assertThat(league(later)).containsEntry("status", "PENDING").containsEntry("winner_id", null);

		setPrice(instrumentId, "90");
		ranking().andExpect(jsonPath("$.data[*].rank", contains(1, 2)))
				.andExpect(jsonPath("$.data[*].userId", contains(ali.userId().intValue(), veli.userId().intValue())))
				.andExpect(jsonPath("$.data[*].totalValue", contains(50100.0, 50000.0)))
				.andExpect(jsonPath("$.data[*].profitLoss", contains(100.0, 0.0)));
		// 39.980 + 100 × 90
		mockMvc.perform(withToken(get("/api/v1/portfolios/" + aliPortfolio), ali.token()))
				.andExpect(jsonPath("$.data.totalValue").value(48980.0));
	}

	@Test
	@DisplayName("FR-LGE-17 / FR-NTF-05 bitmiş lig yeniden işlenince kazanan ve değerler değişmez, ikinci bildirim gitmez")
	void ikinciCalistirma() throws Exception {
		clock.set(END);
		leagueFinishService.finishDue();
		setPrice(instrumentId, "50");

		leagueFinishService.finishDue();
		finishLeague(leagueId).andExpect(status().isOk());

		assertThat(league(leagueId)).containsEntry("winner_id", ali.userId());
		assertThat(finalValue(ali)).isEqualTo("50100.00");
		assertThat(notifications(ali)).hasSize(1);
		assertThat(notifications(veli)).hasSize(1);
	}

	@Test
	@DisplayName("FR-LGE-15 / FR-NTF-05 ayrılmamış her üyeye kazananın adıyla bir okunmamış bildirim gider, ayrılana gitmez")
	void bildirimler() throws Exception {
		// Lig başladığı için yeni üye SQL ile eklenir.
		Investor can = investor("100.00");
		joinLeague(leagueId, can);
		leave(can, leagueId).andExpect(status().isOk());
		clock.set(END);

		leagueFinishService.finishDue();

		for (Investor member : List.of(ali, veli)) {
			assertThat(notifications(member)).singleElement().satisfies(notification -> assertThat(notification)
					.containsEntry("type", "LEAGUE_FINISHED").containsEntry("title", "Lig bitti")
					.containsEntry("body", "Deneme Ligi ligi bitti. Kazanan: Ali Kazanan").containsEntry("is_read", false)
					.containsEntry("created_at", Timestamp.valueOf(END)));
		}
		assertThat(notifications(can)).isEmpty();
		assertThat(finalValue(can)).isNull();
	}

	@Test
	@DisplayName("FR-LGE-18 / FR-TRD-13 / INV-06 bitiş zamanından sonra emir, görev çalışmadan önce de sonra da 422 alır")
	void bitistenSonraEmir() throws Exception {
		clock.set(END);
		order(ali, aliPortfolio, OrderSide.SELL, instrumentId, 1).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Lig bitti, emir verilemez"));

		leagueFinishService.finishDue();

		order(ali, aliPortfolio, OrderSide.SELL, instrumentId, 1).andExpect(status().isUnprocessableContent());
	}

	// 13:00'te piyasa kapanır. Alım: 5 × 101,20 = 506,00 + komisyon 1,01 = 507,01 bloke. Satış: 4 adet bloke.
	@Test
	@DisplayName("FR-TRD-24 / INV-06 lig bitince bekleyen alım ve satış iptal olur, blokajlar çözülür, nakit değişmez")
	void bekleyenEmirler() throws Exception {
		clock.set(LOGIN.plusHours(3));
		Long buy = orderId(order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5));
		Long sell = orderId(order(ali, aliPortfolio, OrderSide.SELL, instrumentId, 4));
		assertThat(reservedCash(aliPortfolio)).isEqualTo("507.01");
		clock.set(END);

		leagueFinishService.finishDue();

		assertThat(count("orders", "id IN (?, ?) AND status = 'CANCELLED'", buy, sell)).isEqualTo(2);
		assertThat(cash(aliPortfolio)).isEqualTo("39980.00");
		assertThat(reservedCash(aliPortfolio)).isEqualTo("0.00");
		assertThat(count("holdings", "portfolio_id = ? AND quantity = 100 AND reserved_quantity = 0", aliPortfolio))
				.isEqualTo(1);
		assertInvariants(aliPortfolio);
		assertThat(finalValue(ali)).isEqualTo("50100.00");
	}

	@Test
	@DisplayName("FR-LGE-19 test adresi süren ligi beklemeden bitirir; başlamamış lig 422, olmayan lig 404 alır")
	void testAdresi() throws Exception {
		Long pending = createLeague(veli, START.plusHours(1), END, marketCode);
		finishLeague(pending).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Başlamamış lig bitirilemez"));
		finishLeague(999_999L).andExpect(status().isNotFound());

		finishLeague(leagueId).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		mockMvc.perform(withToken(get("/api/v1/leagues/" + leagueId), ali.token()))
				.andExpect(jsonPath("$.data.status").value("FINISHED"))
				.andExpect(jsonPath("$.data.endAt").value("2026-12-21T16:00:00"));
		order(ali, aliPortfolio, OrderSide.SELL, instrumentId, 1).andExpect(status().isUnprocessableContent());
		assertThat(league(pending)).containsEntry("status", "PENDING");
	}

	// Hata son adımda, Veli'nin bildirimi yazılırken oluşturulur.
	@Test
	@DisplayName("FR-LGE-15 bitiş yarıda kalırsa hiçbir adımı kalmaz, sıradaki lig yine biter; sonraki turda lig de biter")
	void yaridaKalanBitis() throws Exception {
		Investor can = investor("100.00");
		Long next = addLeague(can, START, END);
		clock.set(LOGIN.plusHours(3));
		Long orderId = orderId(order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5));
		clock.set(END);

		jdbcTemplate.execute("ALTER TABLE notifications ADD CONSTRAINT ck_test_fail CHECK (user_id <> " + veli.userId()
				+ ") NOT VALID");
		try {
			leagueFinishService.finishDue();
		} finally {
			jdbcTemplate.execute("ALTER TABLE notifications DROP CONSTRAINT ck_test_fail");
		}

		assertThat(league(leagueId)).containsEntry("status", "PENDING").containsEntry("winner_id", null);
		assertThat(finalValue(ali)).isNull();
		assertThat(notifications(ali)).isEmpty();
		assertThat(count("orders", "id = ? AND status = 'PENDING'", orderId)).isEqualTo(1);
		assertThat(reservedCash(aliPortfolio)).isEqualTo("507.01");
		assertThat(league(next)).containsEntry("status", "FINISHED").containsEntry("winner_id", can.userId());

		leagueFinishService.finishDue();

		assertThat(league(leagueId)).containsEntry("status", "FINISHED").containsEntry("winner_id", ali.userId());
		assertThat(notifications(veli)).hasSize(1);
		assertThat(reservedCash(aliPortfolio)).isEqualTo("0.00");
	}

	// ---- Yardımcılar ----

	private Investor named(String displayName) throws Exception {
		Investor user = investor("100.00");
		jdbcTemplate.update("UPDATE users SET display_name = ? WHERE id = ?", displayName, user.userId());
		return user;
	}

	private ResultActions ranking() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/leagues/" + leagueId + "/ranking"), veli.token()))
				.andExpect(status().isOk());
	}

	private Map<String, Object> league(Long id) {
		return jdbcTemplate.queryForMap("SELECT status, winner_id FROM leagues WHERE id = ?", id);
	}

	private BigDecimal finalValue(Investor member) {
		return jdbcTemplate.queryForObject("SELECT final_value FROM league_members WHERE league_id = ? AND user_id = ?",
				BigDecimal.class, leagueId, member.userId());
	}

	private List<Map<String, Object>> notifications(Investor user) {
		return jdbcTemplate.queryForList("SELECT * FROM notifications WHERE user_id = ?", user.userId());
	}
}
