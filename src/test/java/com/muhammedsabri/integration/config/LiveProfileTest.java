// P-6.8 – Uygulamanın canlıdaki (profilsiz) ayarla davranışı
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.scheduled.PriceSimulatorJob;
import com.muhammedsabri.service.ISimulatorService;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Profil bilerek YOK. Canlı veritabanına bağlanmaz: adresi @ServiceConnection verir, DB_URL okunmaz.
// @DirtiesContext: context testten sonra kapanır, yoksa simülatör diğer testler boyunca çalışmaya devam ederdi.
@Tag("integration")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(classes = BorsaligWebApplication.class, properties = {
		"jwt.secret=${random.uuid}${random.uuid}", "simulator.interval-seconds=1" })
@DirtiesContext
class LiveProfileTest {

	@Autowired
	private ObjectProvider<PriceSimulatorJob> job;
	@Autowired
	private ISimulatorService simulatorService;
	@Autowired
	private InstrumentRepository instrumentRepository;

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

	private BigDecimal btcPrice() {
		return instrumentRepository.findBySymbol("BTC").orElseThrow().getCurrentPrice();
	}
}
