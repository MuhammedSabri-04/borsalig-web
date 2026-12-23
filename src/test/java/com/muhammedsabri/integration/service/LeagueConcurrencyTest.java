// P-8.7 – Aynı anda gelen lig, üyelik ve emir işlemleri (gerçek PostgreSQL kilitleriyle)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.service.ILeagueService;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Piyasa 11:00'de açılır, testler 10:00'da (LOGIN) başlar: verilen emir önce bekler.
class LeagueConcurrencyTest extends TradingIntegrationTest {

	@Autowired
	private IOrderService orderService;
	@Autowired
	private ILeagueService leagueService;

	private Investor ali;
	private Investor veli;
	private Long leagueId;
	private Long aliPortfolio;
	private Long veliPortfolio;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
		Long marketId = addMarket("11:00", "18:00", true);
		instrumentId = addInstrument(marketId, addSector());
		leagueId = addLeague(investor("100.00"), LOGIN.minusDays(1), LOGIN.plusDays(1));
		allowMarket(leagueId, marketId);
		aliPortfolio = joinLeague(leagueId, ali);
		veliPortfolio = joinLeague(leagueId, veli);
	}

	@Test
	@DisplayName("FR-TRD-24 / FR-TRD-13 / INV-06 lig biterken verilen emir bitişi bekler ve 422 alır, PENDING kalmaz")
	void bitisSirasindaEmir() throws Exception {
		late(this::finish, () -> order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Lig bitti, emir verilemez"));

		assertNothingPending();
	}

	@Test
	@DisplayName("FR-TRD-24 / FR-TRD-22 lig biterken gelen iptal 422 alır, blokaj bir kez çözülür")
	void bitisSirasindaIptal() throws Exception {
		Long orderId = orderId(order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5));

		late(this::finish, () -> cancel(ali, orderId)).andExpect(status().isUnprocessableContent());

		assertThat(count("orders", "id = ? AND status = 'CANCELLED'", orderId)).isEqualTo(1);
		assertNothingPending();
	}

	@Test
	@DisplayName("FR-TRD-24 / INV-06 lig biterken kuyruk çalışırsa bekleyen emir gerçekleşmez, CANCELLED kalır")
	void bitisSirasindaKuyruk() throws Exception {
		Long orderId = orderId(order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5));
		clock.set(LOGIN.plusHours(1));

		late(this::finish, this::processPending);

		assertThat(count("orders", "id = ? AND status = 'CANCELLED'", orderId)).isEqualTo(1);
		assertThat(count("trades", "order_id = ?", orderId)).isZero();
		assertNothingPending();
	}

	// Uygulama iki kopya çalışırsa ya da görevle test adresi çakışırsa.
	@Test
	@DisplayName("FR-LGE-17 / FR-NTF-05 lig aynı anda iki kez bitirilirse üye başına tek bildirim oluşur")
	void ayniAndaIkiBitis() throws Exception {
		late(this::finish, () -> finishLeague(leagueId)).andExpect(status().isOk());

		assertThat(count("notifications", "user_id = ?", ali.userId())).isEqualTo(1);
		assertThat(count("notifications", "user_id = ?", veli.userId())).isEqualTo(1);
	}

	// 5 adet @100: nakit 50.000 − 500 − komisyon 1,00 = 49.499, pozisyon 500, toplam 49.999.
	@Test
	@DisplayName("FR-LGE-15 / INV-05 emir gerçekleşirken gelen bitiş emri bekler, bitiş değeri o emri içerir")
	void emirSirasindaBitis() throws Exception {
		clock.set(LOGIN.plusHours(1));

		late(() -> orderService.createOrder(ali.userId(), new DtoOrderIU(aliPortfolio, instrumentId, OrderSide.BUY,
				OrderType.MARKET, BigDecimal.valueOf(5))), () -> finishLeague(leagueId)).andExpect(status().isOk());

		assertThat(jdbcTemplate.queryForObject(
				"SELECT final_value FROM league_members WHERE league_id = ? AND user_id = ?", BigDecimal.class, leagueId,
				ali.userId())).isEqualTo("49999.00");
		assertInvariants(aliPortfolio);
	}

	// Ali'nin emri commit edilmemişken Veli'ninki sonuçlanır. Kilit ForUpdate olsaydı Veli beklerdi.
	@Test
	@DisplayName("FR-TRD-02 aynı ligdeki iki üyenin emirleri birbirini bekletmez")
	void emirlerBirbiriniBekletmez() {
		new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
			orderService.createOrder(ali.userId(), new DtoOrderIU(aliPortfolio, instrumentId, OrderSide.BUY,
					OrderType.MARKET, BigDecimal.valueOf(5)));
			assertThat(CompletableFuture.supplyAsync(() -> {
				try {
					return order(veli, veliPortfolio, OrderSide.BUY, instrumentId, 5).andReturn().getResponse().getStatus();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			}).orTimeout(10, TimeUnit.SECONDS).join()).isEqualTo(200);
		});
	}

	// ---- Üyelik ----

	// Telefonda "Katıl" düğmesine iki kez basmak.
	@Test
	@DisplayName("FR-LGE-06 aynı kişinin aynı anda iki katılma isteğinden biri 409 alır, tek üyelik ve tek portföy oluşur")
	void ayniAndaIkiKatilma() throws Exception {
		Long pending = createLeague(veli, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		String code = inviteCode(pending);

		late(() -> leagueService.join(ali.userId(), new DtoLeagueJoinIU(code)), () -> join(ali, code))
				.andExpect(status().isConflict());

		assertThat(count("league_members", "league_id = ? AND user_id = ?", pending, ali.userId())).isEqualTo(1);
		assertThat(count("portfolios", "league_id = ? AND user_id = ?", pending, ali.userId())).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-LGE-09 üye çıkarılıp kod yenilenirken eski kodla gelen katılma 404 alır")
	void kodYenilenirkenKatilma() throws Exception {
		Long pending = createLeague(veli, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		String oldCode = inviteCode(pending);
		join(ali, oldCode).andExpect(status().isOk());

		late(() -> leagueService.removeMember(veli.userId(), pending, ali.userId()), () -> join(ali, oldCode))
				.andExpect(status().isNotFound());

		assertThat(count("league_members", "league_id = ?", pending)).isEqualTo(1);
	}

	@Test
	@DisplayName("FR-LGE-21 / FR-LGE-04 lig silinirken gelen katılma 404 alır, 500 değil")
	void silinirkenKatilma() throws Exception {
		Long pending = createLeague(veli, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		String code = inviteCode(pending);

		late(() -> leagueService.delete(veli.userId(), pending), () -> join(ali, code)).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("FR-LGE-23 / INV-06 üye ayrılırken verdiği emir 422 alır, bekleyen emir kalmaz")
	void ayrilirkenEmir() throws Exception {
		late(() -> leagueService.leave(ali.userId(), leagueId),
				() -> order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 5)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Bu ligden ayrıldınız, emir verilemez"));

		assertNothingPending();
	}

	@Test
	@DisplayName("FR-LGE-23 / INV-06 emir verilirken gelen ayrılma emri bekler ve onu da iptal eder")
	void emirVerilirkenAyrilma() throws Exception {
		late(() -> orderService.createOrder(ali.userId(), new DtoOrderIU(aliPortfolio, instrumentId, OrderSide.BUY,
				OrderType.MARKET, BigDecimal.valueOf(5))), () -> leave(ali, leagueId)).andExpect(status().isOk());

		assertThat(count("orders", "portfolio_id = ? AND status = 'CANCELLED'", aliPortfolio)).isEqualTo(1);
		assertNothingPending();
	}

	private void finish() {
		leagueService.finish(leagueId);
	}

	private void assertNothingPending() {
		assertThat(count("orders", "portfolio_id = ? AND status = 'PENDING'", aliPortfolio)).isZero();
		assertThat(cash(aliPortfolio)).isEqualTo("50000.00");
		assertThat(reservedCash(aliPortfolio)).isEqualTo("0.00");
		assertInvariants(aliPortfolio);
	}
}
