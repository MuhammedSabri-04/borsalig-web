// P-6.8 – Fiyat değişikliğinin gerçek PostgreSQL'deki davranışı ve eşzamanlılık
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.MarketEventTarget;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.support.AuthIntegrationTest;

// Saat her testten önce 21 Aralık 2026 pazartesi 10:00'dır (AuthIntegrationTest). Her test kendi piyasasını kurar.
class PriceServiceTest extends AuthIntegrationTest {

	@Autowired
	private IPriceService priceService;
	@Autowired
	private InstrumentRepository instrumentRepository;
	@Autowired
	private PlatformTransactionManager transactionManager;

	private Long sectorId;

	@BeforeEach
	void createSector() {
		sectorId = jdbcTemplate.queryForObject("INSERT INTO sectors (name) VALUES (?) RETURNING id", Long.class,
				newCode());
	}

	// Açık piyasada fiyatın değiştiği burada denenmez: gerçek Random çok seyrek de olsa 0 değişim verebilir.
	// O kısım PriceServiceImplTest'te sabit Random ile denenir.
	@Test
	@DisplayName("FR-SIM-05 kapalı ve pasif piyasadaki varlığın fiyatı simülatör adımından sonra aynıdır")
	void kapaliVePasifPiyasa() {
		Long kapali = addInstrument(addMarket("11:00", "18:00", true), sectorId);
		Long pasif = addInstrument(addMarket("00:00", "00:00", false), sectorId);

		priceService.simulateStep();

		assertThat(price(kapali)).isEqualByComparingTo("100.0000");
		assertThat(price(pasif)).isEqualByComparingTo("100.0000");
	}

	@Test
	@DisplayName("FR-SIM-06 beş dakikada her aktif varlığa 5 kayıt yazılır, piyasası kapalı olana da; pasif varlığa yazılmaz")
	void besDakikadaBesKayit() {
		Long acikta = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		Long kapalida = addInstrument(addMarket("11:00", "18:00", true), sectorId);
		Long pasif = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", pasif);

		for (int dakika = 1; dakika <= 5; dakika++) {
			clock.set(LOGIN.plusMinutes(dakika));
			priceService.recordHistory();
		}

		List<LocalDateTime> beklenen = List.of(LOGIN.plusMinutes(1), LOGIN.plusMinutes(2), LOGIN.plusMinutes(3),
				LOGIN.plusMinutes(4), LOGIN.plusMinutes(5));
		assertThat(historyTimes(acikta)).isEqualTo(beklenen);
		assertThat(historyTimes(kapalida)).isEqualTo(beklenen);
		assertThat(historyTimes(pasif)).isEmpty();
	}

	// Yönetici, fiyatı değiştiren transaction varlığı okuduktan SONRA ve yazmadan ÖNCE pasifleştirir.
	// @DynamicUpdate olmasa fiyat UPDATE'i active kolonunu da okuduğu eski değerle (true) yazardı.
	@Test
	@DisplayName("FR-MKT-11 fiyat değişirken pasifleştirilen varlık pasif kalır, yeni fiyat da kaybolmaz")
	void pasiflestirmeKaybolmaz() {
		Long id = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		TransactionTemplate yonetici = new TransactionTemplate(transactionManager);
		yonetici.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

		new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
			Instrument okunan = instrumentRepository.findById(id).orElseThrow();
			yonetici.executeWithoutResult(
					ic -> jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", id));
			priceService.setPrice(okunan.getSymbol(), new BigDecimal("105.0000"));
		});

		assertThat(price(id)).isEqualByComparingTo("105.0000");
		assertThat(jdbcTemplate.queryForObject("SELECT active FROM instruments WHERE id = ?", Boolean.class, id))
				.isFalse();
	}

	// Kilit olmasa olay 100'ü okur ve 95 yazardı, 101'e çıkaran değişiklik kaybolurdu. Doğrusu: 101 × 0,95 = 95,95.
	@Test
	@DisplayName("FR-SIM-08 fiyat değişirken gelen piyasa olayı bekler ve yeni fiyatın üstüne uygulanır")
	void olayKilidiBekler() throws Exception {
		Long id = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		DtoMarketEventIU istek = new DtoMarketEventIU(MarketEventTarget.SECTOR, sectorId, new BigDecimal("-5"));

		CompletableFuture<DtoMarketEvent> olay = new TransactionTemplate(transactionManager).execute(status -> {
			instrumentRepository.lockActive(null, sectorId).getFirst().setCurrentPrice(new BigDecimal("101.0000"));
			CompletableFuture<DtoMarketEvent> gelen = CompletableFuture
					.supplyAsync(() -> priceService.applyMarketEvent(istek));
			await().atMost(Duration.ofSeconds(10)).until(this::someoneWaitsForLock);
			return gelen;
		});

		assertThat(olay.get(10, TimeUnit.SECONDS).affectedInstruments()).isEqualTo(1);
		assertThat(price(id)).isEqualByComparingTo("95.9500");
	}

	// Awaitility bunu kendi iş parçacığında, yani testin transaction'ı dışında sorar. Aynı transaction içinde
	// PostgreSQL pg_stat_activity'nin ilk okunan hâlini vermeye devam ederdi.
	private boolean someoneWaitsForLock() {
		return jdbcTemplate.queryForObject("""
				SELECT count(*) > 0 FROM pg_stat_activity
				WHERE datname = current_database() AND wait_event_type = 'Lock'""", Boolean.class);
	}

	// Hafta sonu da çalışan bir piyasa. Açılış ve kapanış aynıysa gün boyu açıktır.
	private Long addMarket(String open, String close, boolean active) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO markets (code, name, currency, open_time, close_time, commission_rate, weekend_open, active)
				VALUES (?, 'Deneme Piyasası', 'TRY', ?::time, ?::time, 0.0020, true, ?) RETURNING id""", Long.class,
				newCode(), open, close, active);
	}

	private BigDecimal price(Long instrumentId) {
		return jdbcTemplate.queryForObject("SELECT current_price FROM instruments WHERE id = ?", BigDecimal.class,
				instrumentId);
	}

	private List<LocalDateTime> historyTimes(Long instrumentId) {
		return jdbcTemplate.queryForList(
				"SELECT recorded_at FROM price_history WHERE instrument_id = ? ORDER BY recorded_at",
				LocalDateTime.class, instrumentId);
	}
}
