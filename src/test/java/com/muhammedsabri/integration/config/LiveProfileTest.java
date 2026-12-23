// P-6.8 – Uygulamanın canlıdaki (profilsiz) ayarla davranışı, P-7.7 – bekleyen emir görevi, P-8.7 – lig bitirme görevi
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.config.MutableClock;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.scheduled.PriceSimulatorJob;
import com.muhammedsabri.service.ISimulatorService;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Profil bilerek YOK. Canlı veritabanına bağlanmaz: adresi @ServiceConnection verir, DB_URL okunmaz.
// @DirtiesContext: context testten sonra kapanır, yoksa simülatör diğer testler boyunca çalışmaya devam ederdi.
@Tag("integration")
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest(classes = BorsaligWebApplication.class, properties = {
		"jwt.secret=${random.uuid}${random.uuid}", "simulator.interval-seconds=1",
		"order-queue.interval-seconds=1", "league-finish.interval-seconds=1" })
@DirtiesContext
class LiveProfileTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectProvider<PriceSimulatorJob> job;
	@Autowired
	private ObjectProvider<MutableClock> testClock;
	@Autowired
	private ISimulatorService simulatorService;
	@Autowired
	private InstrumentRepository instrumentRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	// Token'ın geçerli olduğu /users/me ile gösterilir: 404'ün nedeni giriş değil, adresin hiç olmamasıdır.
	@Test
	@DisplayName("NFR-SEC-04 canlı ayarda test adresleri geçerli token'la bile 404 döner, test saati yoktur")
	void testAdresleriYok() throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "canli@test.local", "password": "dogru-sifre", "displayName": "Ali"}"""))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		String token = JsonPath.read(body, "$.data.token");

		mockMvc.perform(withToken(get("/api/v1/users/me"), token)).andExpect(status().isOk());
		mockMvc.perform(withToken(post("/api/test/prices/THYAO?price=1"), token)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Adres bulunamadı"));
		mockMvc.perform(withToken(post("/api/test/clock"), token)).andExpect(status().isNotFound());
		mockMvc.perform(withToken(post("/api/test/orders/process-pending"), token)).andExpect(status().isNotFound());
		mockMvc.perform(withToken(post("/api/test/leagues/1/finish"), token)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Adres bulunamadı"));
		assertThat(testClock.getIfAvailable()).isNull();
	}

	@Test
	@DisplayName("FR-SIM-07 / FR-SIM-10 canlı ayarda simülatör görevi vardır ve çalışır durumdadır")
	void simulatorAcik() {
		assertThat(job.getIfAvailable()).isNotNull();
		assertThat(simulatorService.status().running()).isTrue();
	}

	// Kripto piyasası her an açıktır, sonuç testin çalıştığı saate bağlı değildir.
	// @EnableScheduling unutulsa görev bean'i yine oluşur ama hiç çalışmaz: onu bu test yakalar.
	@Test
	@DisplayName("FR-SIM-02 canlı ayarda BTC'nin fiyatı kendiliğinden değişir")
	void fiyatKendiligindenDegisir() {
		BigDecimal ilk = btcPrice();

		await().atMost(Duration.ofSeconds(10)).until(() -> btcPrice().compareTo(ilk) != 0);
	}

	// Kripto her an açık olduğu için API'den bekleyen emir verilemez, kayıt SQL ile eklenir.
	@Test
	@DisplayName("FR-TRD-20 canlı ayarda bekleyen emir, piyasası açıksa kendiliğinden gerçekleşir")
	void bekleyenEmirKendiligindenIslenir() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "kuyruk@test.local", "password": "dogru-sifre", "displayName": "Ali"}"""))
				.andExpect(status().isOk());
		Long portfolioId = jdbcTemplate.queryForObject("""
				UPDATE portfolios SET reserved_cash = 5000
				WHERE user_id = (SELECT id FROM users WHERE email = 'kuyruk@test.local') RETURNING id""", Long.class);
		Long orderId = jdbcTemplate.queryForObject("""
				INSERT INTO orders (portfolio_id, instrument_id, side, quantity, status, reserved_amount, created_at)
				VALUES (?, (SELECT id FROM instruments WHERE symbol = 'ETH'), 'BUY', 1, 'PENDING', 5000, now())
				RETURNING id""", Long.class, portfolioId);

		await().atMost(Duration.ofSeconds(10)).until(() -> "FILLED".equals(
				jdbcTemplate.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId)));
		assertThat(jdbcTemplate.queryForObject("SELECT reserved_cash FROM portfolios WHERE id = ?", BigDecimal.class,
				portfolioId)).isEqualTo("0.00");
	}

	// API geçmişte biten lig kurdurmaz, kayıtlar SQL ile eklenir.
	@Test
	@DisplayName("FR-LGE-15 canlı ayarda süresi dolan lig kendiliğinden biter ve kazananı yazılır")
	void ligKendiligindenBiter() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "lig@test.local", "password": "dogru-sifre", "displayName": "Ali"}"""))
				.andExpect(status().isOk());
		Long userId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = 'lig@test.local'", Long.class);
		// Tek komutta: görev, üyesi veya portföyü henüz eklenmemiş ligi görmesin.
		Long leagueId = jdbcTemplate.queryForObject("""
				WITH league AS (
					INSERT INTO leagues (name, owner_id, starting_balance, start_at, end_at, invite_code)
					VALUES ('Biten Lig', ?, 50000, now() - interval '3 days', now() - interval '1 day', 'CANLIAAA')
					RETURNING id, owner_id),
				member AS (
					INSERT INTO league_members (league_id, user_id, role, joined_at)
					SELECT id, owner_id, 'OWNER', now() - interval '4 days' FROM league),
				portfolio AS (
					INSERT INTO portfolios (user_id, league_id, cash_balance, starting_balance)
					SELECT owner_id, id, 50000, 50000 FROM league)
				SELECT id FROM league""", Long.class, userId);

		await().atMost(Duration.ofSeconds(10)).until(() -> "FINISHED".equals(
				jdbcTemplate.queryForObject("SELECT status FROM leagues WHERE id = ?", String.class, leagueId)));
		assertThat(jdbcTemplate.queryForObject("SELECT winner_id FROM leagues WHERE id = ?", Long.class, leagueId))
				.isEqualTo(userId);
	}

	private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private BigDecimal btcPrice() {
		return instrumentRepository.findBySymbol("BTC").orElseThrow().getCurrentPrice();
	}
}
