// P-7.7 – Emir ve portföy integration testlerinin ortak hazırlığı, P-8.7 – çakışma kalıbı ve lig kurma
package com.muhammedsabri.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;

// addLeague ve joinLeague ligi SQL ile kurar: başlamış ya da bitmiş lig gibi API'nin kurdurmadığı durumlar için.
// Lig testleri createLeague ile gerçek adresi kullanır.
public abstract class TradingIntegrationTest extends AuthIntegrationTest {

	@Autowired
	protected UserRepository userRepository;
	@Autowired
	protected PortfolioRepository portfolioRepository;
	@Autowired
	protected PlatformTransactionManager transactionManager;

	// portfolioId: kayıtta açılan kişisel portföy.
	protected record Investor(String token, Long userId, Long portfolioId) {
	}

	// Kişisel portföyü verilen nakitle başlamış yeni bir yatırımcı.
	protected Investor investor(String cash) throws Exception {
		return account(RoleName.INVESTOR, cash);
	}

	protected Investor account(RoleName role, String cash) throws Exception {
		String email = newEmail();
		String token = register(email);
		Long userId = userRepository.findByEmail(email).orElseThrow().getId();
		Long portfolioId = portfolioRepository.findByUserIdAndLeagueIsNull(userId).orElseThrow().getId();
		jdbcTemplate.update("UPDATE portfolios SET cash_balance = ?, starting_balance = ? WHERE id = ?",
				new BigDecimal(cash), new BigDecimal(cash), portfolioId);
		Investor user = new Investor(token, userId, portfolioId);
		changeRole(user, role);
		return user;
	}

	// Başlangıç bakiyesi 50.000 olan lig, sahibi OWNER üye olarak ve lig portföyüyle.
	protected Long addLeague(Investor owner, LocalDateTime startAt, LocalDateTime endAt) {
		Long leagueId = jdbcTemplate.queryForObject("""
				INSERT INTO leagues (name, owner_id, starting_balance, start_at, end_at, invite_code)
				VALUES ('Deneme Ligi', ?, 50000, ?, ?, ?) RETURNING id""", Long.class, owner.userId(), startAt, endAt,
				newCode());
		addMember(leagueId, owner, LeagueMemberRole.OWNER);
		addLeaguePortfolio(leagueId, owner);
		return leagueId;
	}

	// Üyeliği ve lig portföyünü açar, portföyün id'sini döner.
	protected Long joinLeague(Long leagueId, Investor investor) {
		addMember(leagueId, investor, LeagueMemberRole.MEMBER);
		return addLeaguePortfolio(leagueId, investor);
	}

	private Long addLeaguePortfolio(Long leagueId, Investor investor) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO portfolios (user_id, league_id, cash_balance, starting_balance)
				VALUES (?, ?, 50000, 50000) RETURNING id""", Long.class, investor.userId(), leagueId);
	}

	// Ligde bu piyasada işlem yapılabilir (FR-LGE-02).
	protected void allowMarket(Long leagueId, Long marketId) {
		jdbcTemplate.update("INSERT INTO league_markets (league_id, market_id) VALUES (?, ?)", leagueId, marketId);
	}

	// API ile kurulan, başlangıç bakiyesi 50.000 olan lig. id'sini döner.
	protected Long createLeague(Investor owner, LocalDateTime startAt, LocalDateTime endAt, String... marketCodes)
			throws Exception {
		return JsonPath.<Integer>read(mockMvc
				.perform(withToken(withBody(post("/api/v1/leagues"),
						leagueJson("Deneme Ligi", "50000", startAt.toString(), endAt.toString(), marketCodes)), owner.token()))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.data.id").longValue();
	}

	protected String inviteCode(Long leagueId) {
		return jdbcTemplate.queryForObject("SELECT invite_code FROM leagues WHERE id = ?", String.class, leagueId);
	}

	// Davet koduyla, gerçek adresten katılma.
	protected ResultActions join(Investor user, String inviteCode) throws Exception {
		return mockMvc.perform(withToken(withBody(post("/api/v1/leagues/join"), joinJson(inviteCode)), user.token()));
	}

	protected static String joinJson(String inviteCode) {
		return "{\"inviteCode\": \"%s\"}".formatted(inviteCode);
	}

	protected ResultActions leave(Investor user, Long leagueId) throws Exception {
		return mockMvc.perform(withToken(post("/api/v1/leagues/" + leagueId + "/leave"), user.token()));
	}

	// Canlıda LeagueFinishJob'un yaptığı iş. Saat ileri alınmış olabileceği için yeni alınan bir token'la çağrılır.
	protected ResultActions finishLeague(Long leagueId) throws Exception {
		return mockMvc.perform(withToken(post("/api/test/leagues/" + leagueId + "/finish"), register(newEmail())));
	}

	protected Long leaguePortfolio(Investor user, Long leagueId) {
		return portfolioRepository.findByUserIdAndLeagueId(user.userId(), leagueId).orElseThrow().getId();
	}

	// startingBalance JSON'a olduğu gibi yazılır ("null" da olabilir).
	protected static String leagueJson(String name, String startingBalance, String startAt, String endAt,
			String... marketCodes) {
		String codes = Stream.of(marketCodes).map(code -> '"' + code + '"').collect(Collectors.joining(", "));
		return """
				{"name": "%s", "startingBalance": %s, "startAt": "%s", "endAt": "%s", "marketCodes": [%s]}"""
				.formatted(name, startingBalance, startAt, endAt, codes);
	}

	protected void changeRole(Investor user, RoleName role) {
		jdbcTemplate.update("UPDATE users SET role_id = (SELECT id FROM roles WHERE name = ?) WHERE id = ?", role.name(),
				user.userId());
	}

	// ---- Emir ----

	// Yatırımcının kişisel portföyüne emir gönderir.
	protected ResultActions order(Investor investor, OrderSide side, Long instrumentId, int quantity) throws Exception {
		return order(investor, investor.portfolioId(), side, instrumentId, quantity);
	}

	protected ResultActions order(Investor investor, Long portfolioId, OrderSide side, Long instrumentId, int quantity)
			throws Exception {
		return mockMvc.perform(withToken(withBody(post("/api/v1/orders"),
				orderJson(portfolioId, side, instrumentId, quantity)), investor.token()));
	}

	protected ResultActions cancel(Investor investor, Long orderId) throws Exception {
		return mockMvc.perform(withToken(post("/api/v1/orders/" + orderId + "/cancel"), investor.token()));
	}

	// Canlıda OrderQueueJob'un yaptığı iş. Saat ileri alınmış olabileceği için yeni alınan bir token'la çağrılır.
	protected ResultActions processPending() throws Exception {
		return mockMvc.perform(withToken(post("/api/test/orders/process-pending"), register(newEmail())))
				.andExpect(status().isOk());
	}

	// Cevaptaki emrin id'si.
	protected static Long orderId(ResultActions response) throws Exception {
		return JsonPath.<Integer>read(response.andReturn().getResponse().getContentAsString(), "$.data.id").longValue();
	}

	protected static String orderJson(Long portfolioId, OrderSide side, Long instrumentId, int quantity) {
		return """
				{"portfolioId": %d, "instrumentId": %d, "side": "%s", "type": "MARKET", "quantity": %d}"""
				.formatted(portfolioId, instrumentId, side, quantity);
	}

	protected void setPrice(Long instrumentId, String price) {
		jdbcTemplate.update("UPDATE instruments SET current_price = ? WHERE id = ?", new BigDecimal(price), instrumentId);
	}

	// ---- Durum ----

	protected BigDecimal cash(Long portfolioId) {
		return jdbcTemplate.queryForObject("SELECT cash_balance FROM portfolios WHERE id = ?", BigDecimal.class,
				portfolioId);
	}

	protected BigDecimal reservedCash(Long portfolioId) {
		return jdbcTemplate.queryForObject("SELECT reserved_cash FROM portfolios WHERE id = ?", BigDecimal.class,
				portfolioId);
	}

	protected int count(String table, String condition, Object... args) {
		return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Integer.class, args);
	}

	// INV-01 ve INV-02'nin denetimi: nakit ve adetler, emir ve işlem kayıtlarından baştan hesaplanıp karşılaştırılır.
	// Pozisyonu SQL ile kurulmuş portföyde kullanılmaz: o pozisyonun işlem kaydı yoktur.
	protected void assertInvariants(Long portfolioId) {
		BigDecimal cash = cash(portfolioId);
		BigDecimal reservedCash = reservedCash(portfolioId);
		assertThat(reservedCash).as("INV-01: 0 ≤ bloke nakit ≤ nakit").isNotNegative().isLessThanOrEqualTo(cash);
		assertThat(reservedCash).as("INV-01: bloke nakit = bekleyen alımların bloke tutarı")
				.isEqualByComparingTo(jdbcTemplate.queryForObject("""
						SELECT coalesce(sum(reserved_amount), 0) FROM orders
						WHERE portfolio_id = ? AND status = 'PENDING' AND side = 'BUY'""", BigDecimal.class, portfolioId));
		assertThat(cash).as("INV-01: nakit = başlangıç − alımlar + satışlar")
				.isEqualByComparingTo(jdbcTemplate.queryForObject("""
						SELECT p.starting_balance + coalesce(sum(CASE o.side
								WHEN 'BUY' THEN -(round(t.price * t.quantity, 2) + t.commission)
								ELSE round(t.price * t.quantity, 2) - t.commission END), 0)
						FROM portfolios p LEFT JOIN orders o ON o.portfolio_id = p.id LEFT JOIN trades t ON t.order_id = o.id
						WHERE p.id = ? GROUP BY p.id""", BigDecimal.class, portfolioId));
		// Satır dönerse o varlıkta kayıtlı adet, hesaplanan adetle tutmuyordur.
		assertThat(jdbcTemplate.queryForList("""
				SELECT e.*, h.quantity, h.reserved_quantity FROM (
					SELECT o.instrument_id,
						coalesce(sum(CASE o.side WHEN 'BUY' THEN t.quantity ELSE -t.quantity END), 0) AS expected_quantity,
						coalesce(sum(o.quantity) FILTER (WHERE o.status = 'PENDING' AND o.side = 'SELL'), 0) AS expected_reserved
					FROM orders o LEFT JOIN trades t ON t.order_id = o.id
					WHERE o.portfolio_id = ? GROUP BY o.instrument_id) e
				FULL JOIN (SELECT * FROM holdings WHERE portfolio_id = ?) h ON h.instrument_id = e.instrument_id
				WHERE coalesce(e.expected_quantity, 0) <> coalesce(h.quantity, 0)
					OR coalesce(e.expected_reserved, 0) <> coalesce(h.reserved_quantity, 0)
					OR h.reserved_quantity > h.quantity""", portfolioId, portfolioId))
				.as("INV-02: adet = alınan − satılan, bloke adet = bekleyen satışlar").isEmpty();
	}

	// ---- Çakışma ----

	// İlk işlem yapılır ama commit edilmeden bekletilir. İkincisi eski kayıtları okur ve satır kilidinde bekler.
	// İlki commit edilince ikincinin okuduğu version eskimiş olur. İkincinin cevabı döner.
	protected ResultActions late(Runnable first, Callable<ResultActions> second) {
		return late(first, second, () -> {
		});
	}

	// firstContinues: ikincisi kilitte beklerken ilk işlemin commit'ten önce yaptığı son iş.
	protected ResultActions late(Runnable first, Callable<ResultActions> second, Runnable firstContinues) {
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
			firstContinues.run();
			return request;
		});
		return late.orTimeout(20, TimeUnit.SECONDS).join();
	}

	private boolean someoneWaitsForLock() {
		return count("pg_stat_activity", "wait_event_type = 'Lock' AND datname = current_database()") > 0;
	}

	private void addMember(Long leagueId, Investor investor, LeagueMemberRole role) {
		jdbcTemplate.update("INSERT INTO league_members (league_id, user_id, role, joined_at) VALUES (?, ?, ?, ?)",
				leagueId, investor.userId(), role.name(), LOGIN);
	}
}
