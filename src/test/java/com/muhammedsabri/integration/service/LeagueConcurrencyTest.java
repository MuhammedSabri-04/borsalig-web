// P-8.7 – Lig biterken gelen emir, iptal ve kuyruk (gerçek PostgreSQL kilitleriyle)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.LeagueStatus;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Piyasa 11:00'de açılır, testler 10:00'da (LOGIN) başlar: verilen emir önce bekler.
class LeagueConcurrencyTest extends TradingIntegrationTest {

	@Autowired
	private LeagueRepository leagueRepository;
	@Autowired
	private IOrderService orderService;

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

	// Lig bitişinin emirleri ilgilendiren kısmı.
	private void finish() {
		leagueRepository.findByIdForUpdate(leagueId).orElseThrow().setStatus(LeagueStatus.FINISHED);
		orderService.cancelPendingOrders(List.of(aliPortfolio, veliPortfolio));
	}

	private void assertNothingPending() {
		assertThat(count("orders", "portfolio_id = ? AND status = 'PENDING'", aliPortfolio)).isZero();
		assertThat(cash(aliPortfolio)).isEqualTo("50000.00");
		assertThat(reservedCash(aliPortfolio)).isEqualTo("0.00");
		assertInvariants(aliPortfolio);
	}
}
