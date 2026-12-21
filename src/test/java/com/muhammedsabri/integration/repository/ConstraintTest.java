// P-4.6 – Veritabanı kısıtlarının kuralı bozan kaydı reddettiği
package com.muhammedsabri.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.model.Holding;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderStatus;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Trade;
import com.muhammedsabri.model.User;
import com.muhammedsabri.model.Watchlist;
import com.muhammedsabri.repository.HoldingRepository;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.repository.WatchlistRepository;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Servis katmanı yokken veritabanının "ikinci kilit" olduğunu gösterir: kuralı bozan kayıt hata alır.
// Her test kendi transaction'ında çalışır ve sonunda geri alınır. Hata mesajında kısıtın adı aranır,
// böylece kayıt başka bir nedenle değil tam o kural yüzünden reddedilmiş olur.
// Silme kuralları (RESTRICT, CASCADE) Hibernate'siz, doğrudan SQL ile denenir.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@SpringBootTest(classes = BorsaligWebApplication.class)
@Transactional
class ConstraintTest {

	@Autowired
	private TestData data;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private InstrumentRepository instrumentRepository;
	@Autowired
	private PortfolioRepository portfolioRepository;
	@Autowired
	private LeagueMemberRepository leagueMemberRepository;
	@Autowired
	private WatchlistRepository watchlistRepository;
	@Autowired
	private HoldingRepository holdingRepository;
	@Autowired
	private OrderRepository orderRepository;
	@Autowired
	private TradeRepository tradeRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@DisplayName("FR-AUTH-03 aynı e-posta iki kez kaydedilemez")
	void duplicateEmail() {
		User first = data.user();
		User second = data.newUser();
		second.setEmail(first.getEmail());

		assertViolation(() -> userRepository.saveAndFlush(second), "uk_users_email");
	}

	@Test
	@DisplayName("FR-AUTH-03 e-posta büyük harfle saklanamaz")
	void emailMustBeLowerCase() {
		User user = data.newUser();
		user.setEmail("Ali@Test.local");

		assertViolation(() -> userRepository.saveAndFlush(user), "ck_users_email_lower");
	}

	@Test
	@DisplayName("FR-MKT-10 aynı sembol iki kez eklenemez")
	void duplicateSymbol() {
		Instrument copy = newInstrument("THYAO");

		assertViolation(() -> instrumentRepository.saveAndFlush(copy), "uk_instruments_symbol");
	}

	@Test
	@DisplayName("FR-MKT-10 sembol küçük harfle saklanamaz")
	void symbolMustBeUpperCase() {
		Instrument lower = newInstrument("thyao2");

		assertViolation(() -> instrumentRepository.saveAndFlush(lower), "ck_instruments_symbol_upper");
	}

	@Test
	@DisplayName("FR-PRT-01 bir kullanıcının ikinci kişisel portföyü olamaz")
	void secondPersonalPortfolio() {
		User user = data.user();
		data.personalPortfolio(user);

		assertViolation(() -> portfolioRepository.saveAndFlush(data.newPortfolio(user, null)),
				"uk_portfolios_one_personal");
	}

	@Test
	@DisplayName("FR-PRT-01 kişisel portföyü olan kullanıcının bir lig portföyü de olabilir")
	void personalAndLeaguePortfolio() {
		User user = data.user();
		data.personalPortfolio(user);
		League league = data.league(user);

		portfolioRepository.saveAndFlush(data.newPortfolio(user, league));

		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM portfolios WHERE user_id = ?",
				Integer.class, user.getId())).isEqualTo(2);
	}

	@Test
	@DisplayName("FR-LGE-06 aynı kullanıcı aynı lige iki kez üye olamaz")
	void duplicateMembership() {
		User owner = data.user();
		User member = data.user();
		League league = data.league(owner);
		leagueMemberRepository.saveAndFlush(data.newMember(league, member, LeagueMemberRole.MEMBER));

		assertViolation(
				() -> leagueMemberRepository.saveAndFlush(data.newMember(league, member, LeagueMemberRole.MEMBER)),
				"uk_league_members_league_user");
	}

	@Test
	@DisplayName("FR-LGE-01 bir ligde ikinci OWNER olamaz")
	void secondOwner() {
		League league = data.league(data.user());
		User other = data.user();

		assertViolation(
				() -> leagueMemberRepository.saveAndFlush(data.newMember(league, other, LeagueMemberRole.OWNER)),
				"uk_league_members_one_owner");
	}

	@Test
	@DisplayName("FR-WCH-01 aynı kullanıcının aynı adlı iki izleme listesi olamaz")
	void duplicateWatchlistName() {
		User user = data.user();
		watchlistRepository.saveAndFlush(newWatchlist(user, "Bankalar"));

		assertViolation(() -> watchlistRepository.saveAndFlush(newWatchlist(user, "Bankalar")),
				"uk_watchlists_user_name");
	}

	@Test
	@DisplayName("FR-WCH-05 aynı varlık bir izleme listesine iki kez eklenemez")
	void duplicateWatchlistItem() {
		Watchlist watchlist = newWatchlist(data.user(), "Favoriler");
		watchlist.getInstruments().add(data.instrument("GARAN"));
		watchlistRepository.saveAndFlush(watchlist);

		assertViolation(() -> jdbcTemplate.update(
				"INSERT INTO watchlist_items (watchlist_id, instrument_id) VALUES (?, ?)",
				watchlist.getId(), data.instrument("GARAN").getId()), "pk_watchlist_items");
	}

	@Test
	@DisplayName("INV-01 nakit negatif olamaz")
	void negativeCash() {
		Portfolio portfolio = data.newPortfolio(data.user(), null);
		portfolio.setCashBalance(new BigDecimal("-0.01"));

		assertViolation(() -> portfolioRepository.saveAndFlush(portfolio), "ck_portfolios_cash_balance");
	}

	@Test
	@DisplayName("INV-01 bloke nakit nakdi aşamaz")
	void reservedCashAboveCash() {
		Portfolio portfolio = data.newPortfolio(data.user(), null);
		portfolio.setCashBalance(new BigDecimal("1000.00"));
		portfolio.setReservedCash(new BigDecimal("1000.01"));

		assertViolation(() -> portfolioRepository.saveAndFlush(portfolio), "ck_portfolios_reserved_cash");
	}

	@Test
	@DisplayName("INV-02 adedi 0 olan pozisyon kaydedilemez")
	void zeroQuantityHolding() {
		Holding holding = newHolding(data.personalPortfolio(data.user()), 0, 0);

		assertViolation(() -> holdingRepository.saveAndFlush(holding), "ck_holdings_quantity");
	}

	@Test
	@DisplayName("INV-02 bloke adet eldeki adedi aşamaz")
	void reservedQuantityAboveQuantity() {
		Holding holding = newHolding(data.personalPortfolio(data.user()), 10, 11);

		assertViolation(() -> holdingRepository.saveAndFlush(holding), "ck_holdings_reserved_quantity");
	}

	@Test
	@DisplayName("FR-TRD-01 reddedilen emir ret nedeni olmadan kaydedilemez")
	void rejectedOrderWithoutReason() {
		Order order = data.newOrder(data.personalPortfolio(data.user()), OrderSide.BUY, OrderStatus.REJECTED);

		assertViolation(() -> orderRepository.saveAndFlush(order), "ck_orders_reject_reason");
	}

	@Test
	@DisplayName("FR-TRD-01 reddedilmemiş emirde ret nedeni olamaz")
	void filledOrderWithReason() {
		Order order = data.newOrder(data.personalPortfolio(data.user()), OrderSide.BUY, OrderStatus.FILLED);
		order.setRejectReason("Yetersiz bakiye");

		assertViolation(() -> orderRepository.saveAndFlush(order), "ck_orders_reject_reason");
	}

	@Test
	@DisplayName("FR-TRD-25 satış emri nakit bloke edemez")
	void sellOrderWithReservedAmount() {
		Order order = data.newOrder(data.personalPortfolio(data.user()), OrderSide.SELL, OrderStatus.PENDING);
		order.setReservedAmount(new BigDecimal("100.00"));

		assertViolation(() -> orderRepository.saveAndFlush(order), "ck_orders_reserved_amount_buy");
	}

	@Test
	@DisplayName("FR-PRT-07 işlem kaydı olan emir silinemez")
	void orderWithTradeCannotBeDeleted() {
		Order order = data.order(data.personalPortfolio(data.user()), OrderStatus.FILLED);
		Trade trade = new Trade();
		trade.setOrder(order);
		trade.setPrice(new BigDecimal("310.0000"));
		trade.setQuantity(10);
		trade.setCommission(new BigDecimal("6.20"));
		trade.setExecutedAt(TestData.NOW);
		tradeRepository.saveAndFlush(trade);

		assertViolation(() -> jdbcTemplate.update("DELETE FROM orders WHERE id = ?", order.getId()),
				"fk_trades_order");
	}

	@Test
	@DisplayName("FR-LGE-21 lig silinince üyelikleri, lig portföyleri ve izinli piyasaları da silinir")
	void deletingLeagueCascades() {
		User owner = data.user();
		User member = data.user();
		League league = data.league(owner);
		leagueMemberRepository.saveAndFlush(data.newMember(league, member, LeagueMemberRole.MEMBER));
		portfolioRepository.saveAndFlush(data.newPortfolio(owner, league));
		Portfolio memberPortfolio = portfolioRepository.saveAndFlush(data.newPortfolio(member, league));
		// İşlemi olmayan (iptal edilmiş) emir portföyle birlikte gider.
		data.order(memberPortfolio, OrderStatus.CANCELLED);

		jdbcTemplate.update("DELETE FROM leagues WHERE id = ?", league.getId());

		assertThat(countByLeague("league_members", league)).isZero();
		assertThat(countByLeague("portfolios", league)).isZero();
		assertThat(countByLeague("league_markets", league)).isZero();
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM orders WHERE portfolio_id = ?",
				Integer.class, memberPortfolio.getId())).isZero();
		// Kullanıcılar kalır.
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM users WHERE id IN (?, ?)",
				Integer.class, owner.getId(), member.getId())).isEqualTo(2);
	}

	private static void assertViolation(Runnable action, String constraint) {
		assertThatThrownBy(action::run)
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining(constraint);
	}

	private int countByLeague(String table, League league) {
		return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE league_id = ?",
				Integer.class, league.getId());
	}

	private Instrument newInstrument(String symbol) {
		Instrument thyao = data.instrument("THYAO");
		Instrument instrument = new Instrument();
		instrument.setMarket(thyao.getMarket());
		instrument.setSector(thyao.getSector());
		instrument.setSymbol(symbol);
		instrument.setName("Kopya");
		instrument.setCurrentPrice(new BigDecimal("1.0000"));
		return instrument;
	}

	private Watchlist newWatchlist(User user, String name) {
		Watchlist watchlist = new Watchlist();
		watchlist.setUser(user);
		watchlist.setName(name);
		return watchlist;
	}

	private Holding newHolding(Portfolio portfolio, int quantity, int reserved) {
		Holding holding = new Holding();
		holding.setPortfolio(portfolio);
		holding.setInstrument(data.instrument("AKBNK"));
		holding.setQuantity(quantity);
		holding.setReservedQuantity(reserved);
		holding.setAvgCost(new BigDecimal("65.0000"));
		return holding;
	}
}
