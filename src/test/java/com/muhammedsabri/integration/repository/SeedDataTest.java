// P-4.6 – V2__seed.sql başlangıç verisinin doğru yüklendiği
package com.muhammedsabri.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PermissionRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Beklenen değerler borsalig-mobile docs/prompts/04-database-design.md §8'den.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@SpringBootTest(classes = BorsaligWebApplication.class)
@Transactional
class SeedDataTest {

	@Autowired
	private RoleRepository roleRepository;
	@Autowired
	private PermissionRepository permissionRepository;
	@Autowired
	private MarketRepository marketRepository;
	@Autowired
	private SectorRepository sectorRepository;
	@Autowired
	private InstrumentRepository instrumentRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@DisplayName("NFR-TST-05 Flyway şemasında 20 uygulama tablosu vardır")
	void twentyTables() {
		Integer tables = jdbcTemplate.queryForObject("""
				SELECT count(*) FROM information_schema.tables
				WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
				  AND table_name <> 'flyway_schema_history'
				""", Integer.class);
		assertThat(tables).isEqualTo(20);
	}

	@Test
	@DisplayName("FR-ROLE-01 dört sabit rol vardır")
	void roles() {
		assertThat(roleRepository.findAll()).extracting(r -> r.getName())
				.containsExactlyInAnyOrder(RoleName.ADMIN, RoleName.MARKET_MANAGER, RoleName.INVESTOR, RoleName.VIEWER);
	}

	@Test
	@DisplayName("FR-ROLE-02 22 yetki kodu vardır, varsayılan eşleme ADMIN 15, MARKET_MANAGER 10, INVESTOR 8, VIEWER 1")
	void permissions() {
		assertThat(permissionRepository.count()).isEqualTo(22);
		assertThat(codes(RoleName.ADMIN)).hasSize(15).contains("ROLE_MANAGE", "USER_DELETE", "LEAGUE_READ")
				.doesNotContain("ORDER_CREATE");
		assertThat(codes(RoleName.MARKET_MANAGER)).hasSize(10).contains("MARKET_EVENT_TRIGGER", "REPORT_READ")
				.doesNotContain("USER_READ", "ORDER_CREATE");
		assertThat(codes(RoleName.INVESTOR)).containsExactlyInAnyOrder("ORDER_CREATE", "ORDER_CANCEL",
				"PORTFOLIO_READ", "LEAGUE_CREATE", "LEAGUE_JOIN", "LEAGUE_READ", "WATCHLIST_MANAGE", "ALERT_MANAGE");
		assertThat(codes(RoleName.VIEWER)).containsExactly("LEAGUE_READ");
	}

	@Test
	@DisplayName("FR-MKT-06 dört piyasa saatleri, komisyonu ve hafta sonu bilgisiyle yüklenir")
	void markets() {
		assertThat(marketRepository.count()).isEqualTo(4);

		Market bist = marketRepository.findByCode("BIST").orElseThrow();
		assertThat(bist.getOpenTime()).isEqualTo(LocalTime.of(10, 0));
		assertThat(bist.getCloseTime()).isEqualTo(LocalTime.of(18, 0));
		assertThat(bist.getCommissionRate()).isEqualByComparingTo("0.0020");
		assertThat(bist.isWeekendOpen()).isFalse();

		Market nasdaq = marketRepository.findByCode("NASDAQ").orElseThrow();
		assertThat(nasdaq.getOpenTime()).isEqualTo(LocalTime.of(17, 30));
		assertThat(nasdaq.getCloseTime()).isEqualTo(LocalTime.of(23, 59));

		Market crypto = marketRepository.findByCode("CRYPTO").orElseThrow();
		assertThat(crypto.getOpenTime()).isEqualTo(crypto.getCloseTime()); // gün boyu açık
		assertThat(crypto.isWeekendOpen()).isTrue();

		Market fx = marketRepository.findByCode("FX").orElseThrow();
		assertThat(fx.getCommissionRate()).isEqualByComparingTo("0.0005");
		assertThat(fx.isWeekendOpen()).isFalse();

		assertThat(sectorRepository.count()).isEqualTo(7);
	}

	@Test
	@DisplayName("FR-MKT-10 14 örnek varlık vardır ve her birinin başlangıç fiyatı fiyat geçmişindeki ilk kayıttır")
	void instrumentsAndPriceHistory() {
		assertThat(instrumentRepository.count()).isEqualTo(14);

		Instrument thyao = instrumentRepository.findBySymbol("THYAO").orElseThrow();
		assertThat(thyao.getCurrentPrice()).isEqualByComparingTo(new BigDecimal("310.0000"));
		assertThat(thyao.getMarket().getCode()).isEqualTo("BIST");
		assertThat(thyao.getSector().getName()).isEqualTo("Havacılık");
		assertThat(instrumentRepository.findBySymbol("BTC").orElseThrow().getCurrentPrice())
				.isEqualByComparingTo("95000");

		Integer matching = jdbcTemplate.queryForObject("""
				SELECT count(*) FROM price_history ph
				JOIN instruments i ON i.id = ph.instrument_id
				WHERE ph.price = i.current_price
				""", Integer.class);
		assertThat(matching).isEqualTo(14);
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM price_history", Integer.class)).isEqualTo(14);
	}

	private Set<String> codes(RoleName name) {
		return roleRepository.findByName(name).orElseThrow().getPermissions().stream()
				.map(Permission::getCode)
				.collect(Collectors.toSet());
	}
}
