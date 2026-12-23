// P-7.7 – Aynı anda gelen emirler ve yarıda kalan emir (gerçek PostgreSQL ile)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.support.TradingIntegrationTest;

class OrderConcurrencyTest extends TradingIntegrationTest {

	@Autowired
	private IOrderService orderService;
	@Autowired
	private PlatformTransactionManager transactionManager;

	private Investor ali;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("1000.00");
		instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
	}

	@Test
	@DisplayName("FR-TRD-19 / INV-02 10 adet varken aynı anda iki adet-10 satıştan tam biri geçer, nakit tek satış kadar artar")
	void ayniAndaIkiSatis() throws Exception {
		ali = investor("10000.00");
		order(ali, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());

		assertOnlyOneSucceeds(together(OrderSide.SELL, 10));

		// 10.000 − 1.002,00 + 998,00
		assertThat(cash(ali.portfolioId())).isEqualTo("9996.00");
		assertThat(count("holdings", "portfolio_id = ?", ali.portfolioId())).isZero();
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-19 / INV-01 nakit 1.000 iken aynı anda iki adet-6 @100 alımdan tam biri geçer, nakit eksiye düşmez")
	void ayniAndaIkiAlim() throws Exception {
		assertOnlyOneSucceeds(together(OrderSide.BUY, 6));

		assertThat(cash(ali.portfolioId())).isEqualTo("398.80");
		assertThat(count("holdings", "portfolio_id = ? AND quantity = 6", ali.portfolioId())).isEqualTo(1);
		assertInvariants(ali.portfolioId());
	}

	// Yukarıdaki iki testte istekler şans eseri sırayla da işlenebilir. Buradan sonra çakışma kesin olarak kurulur.

	@Test
	@DisplayName("FR-TRD-19 çakışan satışta geç kalan 409 (1003) alır, tekrar denerse artık adet olmadığı için 422")
	void cakisanSatis() throws Exception {
		order(ali, OrderSide.BUY, instrumentId, 5).andExpect(status().isOk());

		late(OrderSide.SELL, 5).andExpect(status().isConflict()).andExpect(jsonPath("$.exception.code").value("1003"));
		order(ali, OrderSide.SELL, instrumentId, 5).andExpect(status().isUnprocessableContent());

		assertInvariants(ali.portfolioId());
	}

	// Pozisyon henüz yok, ikisi de oluşturmak ister: unique kısıta takılıp 500 değil, 409 dönmeli.
	@Test
	@DisplayName("FR-TRD-19 aynı varlığın çakışan iki ilk alımında geç kalan 409 (1003) alır")
	void cakisanIlkAlim() throws Exception {
		late(OrderSide.BUY, 4).andExpect(status().isConflict()).andExpect(jsonPath("$.exception.code").value("1003"));

		assertThat(cash(ali.portfolioId())).isEqualTo("599.20");
		assertThat(count("orders", "portfolio_id = ?", ali.portfolioId())).isEqualTo(1);
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-19 / FR-TRD-25 kapalı piyasada çakışan iki alımda da aynı nakit iki kez bloke edilmez")
	void cakisanBekleyenAlim() throws Exception {
		instrumentId = addInstrument(addMarket("11:00", "18:00", true), addSector());

		late(OrderSide.BUY, 5).andExpect(status().isConflict()).andExpect(jsonPath("$.exception.code").value("1003"));

		assertThat(reservedCash(ali.portfolioId())).isEqualTo("501.00");
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-22 / FR-TRD-27 aynı emre çakışan iki iptalde geç kalan 409 alır, blokaj bir kez çözülür")
	void cakisanIptal() throws Exception {
		instrumentId = addInstrument(addMarket("11:00", "18:00", true), addSector());
		Long orderId = orderId(order(ali, OrderSide.BUY, instrumentId, 5));
		// Blokaj iki kez çözülseydi bu emrinki de giderdi.
		order(ali, OrderSide.BUY, instrumentId, 4).andExpect(status().isOk());

		late(() -> orderService.cancel(ali.userId(), orderId), () -> cancel(ali, orderId))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.exception.code").value("1003"));

		assertThat(reservedCash(ali.portfolioId())).isEqualTo("400.80");
		assertInvariants(ali.portfolioId());
	}

	// Hata, nakit ve pozisyon değiştikten sonraki son adımda (işlem kaydı) oluşturulur.
	@Test
	@DisplayName("FR-TRD-28 işlem kaydı yazılırken hata olursa nakit, pozisyon ve emir önceki hâlinde kalır")
	void yaridaKalanEmir() throws Exception {
		ali = investor("10000.00");
		order(ali, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());
		List<Map<String, Object>> before = state();

		jdbcTemplate.execute("ALTER TABLE trades ADD CONSTRAINT ck_test_fail CHECK (quantity <> 7) NOT VALID");
		try {
			for (OrderSide side : OrderSide.values()) {
				order(ali, side, instrumentId, 7).andExpect(status().isInternalServerError());
				assertThat(state()).isEqualTo(before);
			}
		} finally {
			jdbcTemplate.execute("ALTER TABLE trades DROP CONSTRAINT ck_test_fail");
		}
		assertInvariants(ali.portfolioId());
	}

	// Kuyruk emri gerçekleştirmiş ama commit etmemişken kullanıcı iptal ister.
	@Test
	@DisplayName("FR-TRD-20 / FR-TRD-22 kuyruk emri işlerken gelen iptal 409 alır, emir FILLED kalır")
	void kuyrukIslerkenIptal() throws Exception {
		Long orderId = pendingBuy(5);

		late(() -> orderService.processPendingOrder(orderId), () -> cancel(ali, orderId))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.exception.code").value("1003"));

		assertOrder(orderId, "FILLED", "499.00", "0.00");
	}

	// Kuyruk emri bekliyor diye okumuşken kullanıcının iptali commit edilir.
	@Test
	@DisplayName("FR-TRD-20 / FR-TRD-22 iptal önce biterse kuyruk emri gerçekleştirmez, kuyruk da hata vermez")
	void iptalKuyruktanOnce() throws Exception {
		Long orderId = pendingBuy(5);

		late(() -> orderService.cancel(ali.userId(), orderId), this::processPending).andExpect(status().isOk());

		assertOrder(orderId, "CANCELLED", "1000.00", "0.00");
	}

	@Test
	@DisplayName("FR-TRD-28 / FR-TRD-20 kuyrukta hata alan emir blokajıyla bekler, sıradaki işlenir; sonraki turda gerçekleşir")
	void kuyruktaYaridaKalanEmir() throws Exception {
		ali = investor("10000.00");
		Long failing = pendingBuy(7);
		clock.set(LOGIN);
		Long next = orderId(order(ali, OrderSide.BUY, instrumentId, 1));
		clock.set(LOGIN.plusHours(1));

		jdbcTemplate.execute("ALTER TABLE trades ADD CONSTRAINT ck_test_fail CHECK (quantity <> 7) NOT VALID");
		try {
			processPending();
		} finally {
			jdbcTemplate.execute("ALTER TABLE trades DROP CONSTRAINT ck_test_fail");
		}
		// 7 adetlik emrin 701,40'ı bloke kalır, sadece 1 adetlik emir (100,20) ödenir.
		assertOrder(failing, "PENDING", "9899.80", "701.40");
		assertOrder(next, "FILLED", "9899.80", "701.40");

		processPending();
		assertOrder(failing, "FILLED", "9198.40", "0.00");
	}

	// Piyasa 11:00'de açılır. Emir 10:00'da verilir ve bekler, sonra saat açılışa alınır.
	private Long pendingBuy(int quantity) throws Exception {
		instrumentId = addInstrument(addMarket("11:00", "18:00", true), addSector());
		clock.set(LOGIN);
		Long orderId = orderId(order(ali, OrderSide.BUY, instrumentId, quantity)
				.andExpect(jsonPath("$.data.status").value("PENDING")));
		clock.set(LOGIN.plusHours(1));
		return orderId;
	}

	private void assertOrder(Long orderId, String status, String cash, String reservedCash) {
		assertThat(jdbcTemplate.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId))
				.isEqualTo(status);
		assertThat(cash(ali.portfolioId())).isEqualTo(cash);
		assertThat(reservedCash(ali.portfolioId())).isEqualTo(reservedCash);
		assertInvariants(ali.portfolioId());
	}

	// İki isteği aynı anda başlatır, durum kodlarını döner.
	private List<Integer> together(OrderSide side, int quantity) {
		CyclicBarrier start = new CyclicBarrier(2);
		List<CompletableFuture<Integer>> requests = List.of(1, 2).stream().map(each -> CompletableFuture.supplyAsync(() -> {
			try {
				start.await(10, TimeUnit.SECONDS);
				return order(ali, side, instrumentId, quantity).andReturn().getResponse().getStatus();
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		})).toList();
		return requests.stream().map(request -> request.orTimeout(20, TimeUnit.SECONDS).join()).toList();
	}

	private static void assertOnlyOneSucceeds(List<Integer> statuses) {
		assertThat(statuses).containsOnlyOnce(200);
		assertThat(statuses).filteredOn(status -> status != 200).singleElement().isIn(409, 422);
	}

	// Aynı emirden iki tane.
	private ResultActions late(OrderSide side, int quantity) {
		return late(() -> orderService.createOrder(ali.userId(), new DtoOrderIU(ali.portfolioId(), instrumentId, side,
				OrderType.MARKET, BigDecimal.valueOf(quantity))), () -> order(ali, side, instrumentId, quantity));
	}

	// İlk işlem yapılır ama commit edilmeden bekletilir. İkincisi eski kayıtları okur ve satır kilidinde bekler.
	// İlki commit edilince ikincinin okuduğu version eskimiş olur. İkincinin cevabı döner.
	private ResultActions late(Runnable first, Callable<ResultActions> second) {
		CompletableFuture<ResultActions> late = new TransactionTemplate(transactionManager).execute(status -> {
			first.run();
			portfolioRepository.flush();
			CompletableFuture<ResultActions> request = CompletableFuture.supplyAsync(() -> {
				try {
					return second.call();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			await().atMost(Duration.ofSeconds(10)).until(this::someoneWaitsForLock);
			return request;
		});
		return late.orTimeout(20, TimeUnit.SECONDS).join();
	}

	private boolean someoneWaitsForLock() {
		return count("pg_stat_activity", "wait_event_type = 'Lock' AND datname = current_database()") > 0;
	}

	private List<Map<String, Object>> state() {
		return List.of(
				jdbcTemplate.queryForMap("SELECT cash_balance, reserved_cash, version FROM portfolios WHERE id = ?",
						ali.portfolioId()),
				jdbcTemplate.queryForMap("SELECT quantity, reserved_quantity, avg_cost, version FROM holdings WHERE portfolio_id = ?",
						ali.portfolioId()),
				jdbcTemplate.queryForMap("SELECT count(*), max(id) FROM orders WHERE portfolio_id = ?", ali.portfolioId()));
	}
}
