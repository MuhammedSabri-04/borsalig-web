// P-7.7 – Portföy listesi, detayı ve işlem geçmişi (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Emir adresi P-7.3'te gelir: burada pozisyon ve işlemler SQL ile kurulur, okuma adresleri denenir.
class PortfolioControllerTest extends TradingIntegrationTest {

	private static final String PORTFOLIOS = "/api/v1/portfolios";

	@Autowired
	private IOrderService orderService;

	private Investor ali;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("10000.00");
		instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
	}

	@Test
	@DisplayName("FR-PRT-02 yeni yatırımcının listesinde sadece kişisel portföyü vardır, lig alanları boştur")
	void kisiselPortfoy() throws Exception {
		read(PORTFOLIOS).andExpect(status().isOk())
				.andExpect(jsonPath("$.data", hasSize(1)))
				.andExpect(jsonPath("$.data[0].id").value(ali.portfolioId()))
				.andExpect(jsonPath("$.data[0].leagueId").isEmpty())
				.andExpect(jsonPath("$.data[0].leagueName").isEmpty())
				.andExpect(jsonPath("$.data[0].leagueStatus").isEmpty())
				.andExpect(jsonPath("$.data[0].leftAt").isEmpty())
				.andExpect(jsonPath("$.data[0].cashBalance").value(10000.0))
				.andExpect(jsonPath("$.data[0].totalValue").value(10000.0));
	}

	// Lig 11:00'de başlar, 12:00'de biter. Veritabanındaki durum hep PENDING'dir, cevaptaki durum saatten gelir.
	@Test
	@DisplayName("FR-PRT-02 / FR-LGE-25 lig portföyünün durumu saate göre PENDING, ACTIVE ve FINISHED olur")
	void ligDurumu() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN.plusHours(1), LOGIN.plusHours(2));
		Long portfolioId = joinLeague(leagueId, ali);
		addHolding(portfolioId, 10, 0, "90.0000");

		read(PORTFOLIOS).andExpect(jsonPath("$.data[*].id", contains(ali.portfolioId().intValue(), portfolioId.intValue())))
				.andExpect(jsonPath("$.data[1].leagueId").value(leagueId))
				.andExpect(jsonPath("$.data[1].leagueName").value("Deneme Ligi"))
				.andExpect(jsonPath("$.data[1].leagueStatus").value("PENDING"))
				.andExpect(jsonPath("$.data[1].leftAt").isEmpty())
				.andExpect(jsonPath("$.data[1].cashBalance").value(50000.0))
				.andExpect(jsonPath("$.data[1].totalValue").value(51000.0));
		clock.set(LOGIN.plusHours(1));
		read(PORTFOLIOS).andExpect(jsonPath("$.data[1].leagueStatus").value("ACTIVE"));
		clock.set(LOGIN.plusHours(2));
		read(PORTFOLIOS).andExpect(jsonPath("$.data[1].leagueStatus").value("FINISHED"));
	}

	@Test
	@DisplayName("FR-PRT-02 / FR-LGE-23 ayrılan üyenin portföyü leftAt dolu olarak listede kalır")
	void ayrilanUye() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN.minusHours(1), LOGIN.plusHours(2));
		joinLeague(leagueId, ali);
		jdbcTemplate.update("UPDATE league_members SET left_at = ? WHERE league_id = ? AND user_id = ?", LOGIN, leagueId,
				ali.userId());

		read(PORTFOLIOS).andExpect(jsonPath("$.data", hasSize(2)))
				.andExpect(jsonPath("$.data[1].leftAt").value("2026-12-21T10:00:00"));
	}

	@Test
	@DisplayName("FR-PRT-02 leagueId sadece o ligin portföyünü getirir, üye olunmayan lig boş liste verir")
	void ligeGoreSuzme() throws Exception {
		Investor veli = investor("100.00");
		Long mine = addLeague(veli, LOGIN, LOGIN.plusHours(2));
		Long portfolioId = joinLeague(mine, ali);
		Long notMine = addLeague(veli, LOGIN, LOGIN.plusHours(2));
		addLeaguePortfolio(notMine, veli);

		read(PORTFOLIOS + "?leagueId=" + mine).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id", contains(portfolioId.intValue())));
		read(PORTFOLIOS + "?leagueId=" + notMine).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));
		read(PORTFOLIOS + "?leagueId=abc").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("leagueId"));
	}

	// Gereksinimdeki örnek: 100'den 10 adet alınmış (komisyon 2), sonra fiyat 110 olmuş.
	@Test
	@DisplayName("FR-PRT-03 / FR-PRT-04 / FR-PRT-05 / INV-03 fiyat değişince detaydaki bütün değerler güncel fiyatla gelir")
	void detay() throws Exception {
		jdbcTemplate.update("UPDATE portfolios SET cash_balance = 8998, reserved_cash = 501 WHERE id = ?",
				ali.portfolioId());
		addHolding(ali.portfolioId(), 10, 4, "100.0000");
		String symbol = jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class,
				instrumentId);
		mockMvc.perform(withToken(post("/api/test/prices/" + symbol + "?price=110"), ali.token()))
				.andExpect(status().isOk());

		read(PORTFOLIOS + "/" + ali.portfolioId()).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(ali.portfolioId()))
				.andExpect(jsonPath("$.data.cashBalance").value(8998.0))
				.andExpect(jsonPath("$.data.reservedCash").value(501.0))
				.andExpect(jsonPath("$.data.availableCash").value(8497.0))
				.andExpect(jsonPath("$.data.holdingsValue").value(1100.0))
				.andExpect(jsonPath("$.data.totalValue").value(10098.0))
				.andExpect(jsonPath("$.data.startingBalance").value(10000.0))
				.andExpect(jsonPath("$.data.profitLoss").value(98.0))
				.andExpect(jsonPath("$.data.holdings", hasSize(1)))
				.andExpect(jsonPath("$.data.holdings[0].instrumentId").value(instrumentId))
				.andExpect(jsonPath("$.data.holdings[0].symbol").value(symbol))
				.andExpect(jsonPath("$.data.holdings[0].name").value("Deneme Varlığı"))
				.andExpect(jsonPath("$.data.holdings[0].marketCode").isNotEmpty())
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(10))
				.andExpect(jsonPath("$.data.holdings[0].reservedQuantity").value(4))
				.andExpect(jsonPath("$.data.holdings[0].availableQuantity").value(6))
				.andExpect(jsonPath("$.data.holdings[0].avgCost").value(100.0))
				.andExpect(jsonPath("$.data.holdings[0].currentPrice").value(110.0))
				.andExpect(jsonPath("$.data.holdings[0].marketValue").value(1100.0))
				.andExpect(jsonPath("$.data.holdings[0].profitLoss").value(100.0))
				.andExpect(jsonPath("$.data.holdings[0].profitLossPercent").value(10.0));
		read("/api/v1/instruments/" + instrumentId).andExpect(jsonPath("$.data.currentPrice").value(110.0));
	}

	// İstek nakdi okur, kilitli holdings tablosunda bekler. O sırada 10 adet @100 alım commit edilir.
	// Eski nakit (10.000) yeni pozisyonla (1.000) toplansaydı 11.000 görünürdü.
	@ParameterizedTest(name = "{0}")
	@CsvSource({ "detay, /{id}, $.data.totalValue", "liste, '', $.data[0].totalValue" })
	@DisplayName("INV-03 / FR-PRT-04 portföy okunurken gerçekleşen alım toplam değeri bozmaz")
	void okunurkenAlim(String name, String path, String totalValue) throws Exception {
		String url = PORTFOLIOS + path.replace("{id}", ali.portfolioId().toString());

		late(() -> {
			jdbcTemplate.execute("LOCK TABLE holdings IN ACCESS EXCLUSIVE MODE");
			orderService.createOrder(ali.userId(), new DtoOrderIU(ali.portfolioId(), instrumentId, OrderSide.BUY,
					OrderType.MARKET, BigDecimal.TEN));
		}, () -> read(url)).andExpect(status().isOk()).andExpect(jsonPath(totalValue).value(10000.0));

		// Tutar 1.000, komisyon 2.
		read(url).andExpect(jsonPath(totalValue).value(9998.0));
	}

	@Test
	@DisplayName("FR-PRT-03 pozisyonlar sembole göre sıralı gelir, pozisyonsuz portföyde liste boştur")
	void pozisyonSirasi() throws Exception {
		read(PORTFOLIOS + "/" + ali.portfolioId()).andExpect(jsonPath("$.data.holdings", hasSize(0)))
				.andExpect(jsonPath("$.data.holdingsValue").value(0.0));

		for (String symbol : new String[] { "THYAO", "AKBNK", "GARAN" }) {
			jdbcTemplate.update("""
					INSERT INTO holdings (portfolio_id, instrument_id, quantity, avg_cost)
					SELECT ?, id, 1, 100 FROM instruments WHERE symbol = ?""", ali.portfolioId(), symbol);
		}
		read(PORTFOLIOS + "/" + ali.portfolioId())
				.andExpect(jsonPath("$.data.holdings[*].symbol", contains("AKBNK", "GARAN", "THYAO")));
	}

	// İlk iki işlem aynı saniyededir: sıralarını id belirler. Bekleyen ve reddedilen emirler işlem üretmez.
	@Test
	@DisplayName("FR-PRT-07 işlem geçmişi yeniden eskiye sıralıdır, sadece gerçekleşen emirler görünür")
	void islemGecmisi() throws Exception {
		Long first = addTrade("BUY", 10, "100.0000", "2.00", LOGIN);
		Long second = addTrade("BUY", 5, "101.0000", "1.01", LOGIN);
		Long third = addTrade("SELL", 3, "110.5000", "0.66", LOGIN.plusMinutes(1));
		addOrder("BUY", "PENDING", 1);
		addOrder("BUY", "REJECTED", 1);

		read(PORTFOLIOS + "/" + ali.portfolioId() + "/trades").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].orderId",
						contains(third.intValue(), second.intValue(), first.intValue())))
				.andExpect(jsonPath("$.data.totalElements").value(3))
				.andExpect(jsonPath("$.data.content[0].id").isNotEmpty())
				.andExpect(jsonPath("$.data.content[0].instrumentId").value(instrumentId))
				.andExpect(jsonPath("$.data.content[0].symbol").isNotEmpty())
				.andExpect(jsonPath("$.data.content[0].side").value("SELL"))
				.andExpect(jsonPath("$.data.content[0].quantity").value(3))
				.andExpect(jsonPath("$.data.content[0].price").value(110.5))
				.andExpect(jsonPath("$.data.content[0].commission").value(0.66))
				.andExpect(jsonPath("$.data.content[0].executedAt").value("2026-12-21T10:01:00"));
	}

	@Test
	@DisplayName("FR-PRT-07 / NFR-API-04 işlem geçmişi sayfalıdır, sınır dışı sayfa boyutu 400 alır")
	void islemSayfalari() throws Exception {
		for (int minute = 0; minute < 3; minute++) {
			addTrade("BUY", 1, "100.0000", "0.20", LOGIN.plusMinutes(minute));
		}
		String trades = PORTFOLIOS + "/" + ali.portfolioId() + "/trades";

		read(trades + "?page=1&size=2").andExpect(jsonPath("$.data.content", hasSize(1)))
				.andExpect(jsonPath("$.data.content[0].executedAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.totalPages").value(2));
		read(trades + "?size=101").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("size"));
	}

	@Test
	@DisplayName("FR-PRT-06 olmayan portföyün detayı ve işlem geçmişi 404 alır")
	void olmayanPortfoy() throws Exception {
		for (String path : new String[] { "/999999", "/999999/trades" }) {
			read(PORTFOLIOS + path).andExpect(status().isNotFound())
					.andExpect(jsonPath("$.exception.code").value("1001"))
					.andExpect(jsonPath("$.exception.message").value("Portföy bulunamadı"));
		}
	}

	private ResultActions read(String path) throws Exception {
		return mockMvc.perform(withToken(get(path), ali.token()));
	}

	private void addHolding(Long portfolioId, int quantity, int reserved, String avgCost) {
		jdbcTemplate.update("""
				INSERT INTO holdings (portfolio_id, instrument_id, quantity, reserved_quantity, avg_cost)
				VALUES (?, ?, ?, ?, ?)""", portfolioId, instrumentId, quantity, reserved, new BigDecimal(avgCost));
	}

	private Long addOrder(String side, String status, int quantity) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO orders (portfolio_id, instrument_id, side, quantity, status, reject_reason, created_at)
				VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id""", Long.class, ali.portfolioId(), instrumentId, side, quantity,
				status, status.equals("REJECTED") ? "Yetersiz bakiye" : null, LOGIN);
	}

	// Gerçekleşen emri ve işlemini ekler, emrin id'sini döner.
	private Long addTrade(String side, int quantity, String price, String commission, LocalDateTime executedAt) {
		Long orderId = addOrder(side, "FILLED", quantity);
		jdbcTemplate.update("INSERT INTO trades (order_id, price, quantity, commission, executed_at) VALUES (?, ?, ?, ?, ?)",
				orderId, new BigDecimal(price), quantity, new BigDecimal(commission), executedAt);
		return orderId;
	}
}
