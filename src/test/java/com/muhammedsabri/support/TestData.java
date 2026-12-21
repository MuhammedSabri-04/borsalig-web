// P-4.6 – Integration testleri için test verisi kurucu
package com.muhammedsabri.support;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderStatus;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;

// Testler kendi verisini kurar. Piyasa, varlık ve roller V2__seed.sql'den gelir.
// @Import ile bean olarak eklenir; save'ler testin transaction'ına katılır (varsa).
public class TestData {

	// Sabit zaman: testler gerçek saate bağlı olmaz (NFR-TST-02).
	public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 12, 0);

	private static final AtomicInteger SEQ = new AtomicInteger();

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PortfolioRepository portfolioRepository;
	private final LeagueRepository leagueRepository;
	private final LeagueMemberRepository leagueMemberRepository;
	private final MarketRepository marketRepository;
	private final InstrumentRepository instrumentRepository;
	private final OrderRepository orderRepository;

	public TestData(UserRepository userRepository, RoleRepository roleRepository,
			PortfolioRepository portfolioRepository, LeagueRepository leagueRepository,
			LeagueMemberRepository leagueMemberRepository, MarketRepository marketRepository,
			InstrumentRepository instrumentRepository, OrderRepository orderRepository) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.portfolioRepository = portfolioRepository;
		this.leagueRepository = leagueRepository;
		this.leagueMemberRepository = leagueMemberRepository;
		this.marketRepository = marketRepository;
		this.instrumentRepository = instrumentRepository;
		this.orderRepository = orderRepository;
	}

	// Kaydedilmemiş, geçerli bir kullanıcı: testler alanını bozup kaydetmeyi dener.
	public User newUser() {
		User user = new User();
		user.setEmail("user" + SEQ.incrementAndGet() + "@test.local");
		user.setPasswordHash("$2a$10$abcdefghijklmnopqrstuuMkQ4Z1y6Y9q0H2b3c4d5e6f7g8h9i0j");
		user.setDisplayName("Test Kullanıcı");
		user.setRole(roleRepository.findByName(RoleName.INVESTOR).orElseThrow());
		user.setCreatedAt(NOW);
		return user;
	}

	public User user() {
		return userRepository.saveAndFlush(newUser());
	}

	public Portfolio newPortfolio(User user, League league) {
		Portfolio portfolio = new Portfolio();
		portfolio.setUser(user);
		portfolio.setLeague(league);
		portfolio.setCashBalance(new BigDecimal("100000.00"));
		portfolio.setStartingBalance(new BigDecimal("100000.00"));
		return portfolio;
	}

	public Portfolio personalPortfolio(User user) {
		return portfolioRepository.saveAndFlush(newPortfolio(user, null));
	}

	// Sahibiyle (OWNER üyeliği) birlikte, BIST'e izinli bir lig.
	public League league(User owner) {
		League league = new League();
		league.setName("Test Ligi");
		league.setOwner(owner);
		league.setStartingBalance(new BigDecimal("50000.00"));
		league.setStartAt(NOW.plusDays(1));
		league.setEndAt(NOW.plusDays(8));
		league.setInviteCode(String.format("T%07d", SEQ.incrementAndGet()));
		league.getMarkets().add(market("BIST"));
		leagueRepository.saveAndFlush(league);
		leagueMemberRepository.saveAndFlush(newMember(league, owner, LeagueMemberRole.OWNER));
		return league;
	}

	public LeagueMember newMember(League league, User user, LeagueMemberRole role) {
		LeagueMember member = new LeagueMember();
		member.setLeague(league);
		member.setUser(user);
		member.setRole(role);
		member.setJoinedAt(NOW);
		return member;
	}

	public Market market(String code) {
		return marketRepository.findByCode(code).orElseThrow();
	}

	public Instrument instrument(String symbol) {
		return instrumentRepository.findBySymbol(symbol).orElseThrow();
	}

	// Kaydedilmemiş, geçerli bir emir (bekleyen alım).
	public Order newOrder(Portfolio portfolio, OrderSide side, OrderStatus status) {
		Order order = new Order();
		order.setPortfolio(portfolio);
		order.setInstrument(instrument("THYAO"));
		order.setSide(side);
		order.setQuantity(10);
		order.setStatus(status);
		order.setCreatedAt(NOW);
		return order;
	}

	public Order order(Portfolio portfolio, OrderStatus status) {
		return orderRepository.saveAndFlush(newOrder(portfolio, OrderSide.BUY, status));
	}
}
