// P-6.7 – Zamanlanmış görevlerin ne zaman ne çağırdığı
package com.muhammedsabri.unit.scheduled;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import com.muhammedsabri.scheduled.PriceSimulatorJob;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.ISimulatorService;

@ExtendWith(MockitoExtension.class)
class PriceSimulatorJobTest {

	@Mock
	private IPriceService priceService;
	@Mock
	private ISimulatorService simulatorService;
	@InjectMocks
	private PriceSimulatorJob job;

	@Test
	@DisplayName("FR-SIM-02 simülatör çalışırken her adımda fiyat adımı atılır")
	void calisirken() {
		when(simulatorService.isRunning()).thenReturn(true);

		job.step();

		verify(priceService).simulateStep();
	}

	@Test
	@DisplayName("FR-SIM-09 / FR-SIM-06 simülatör durmuşken fiyat adımı atılmaz ama dakikalık kayıt sürer")
	void durmusken() {
		when(simulatorService.isRunning()).thenReturn(false);

		job.step();
		job.recordPrices();

		verify(priceService, never()).simulateStep();
		verify(priceService).recordHistory();
	}

	// Beş dakika beklenmez: metodun üstündeki cron ifadesinin sonraki zamanları hesaplanır.
	@Test
	@DisplayName("FR-SIM-06 dakikalık kayıt 10:00:00'dan sonraki 5 dakikada 5 kez, her dakikanın başında çalışır")
	void dakikadaBir() throws Exception {
		String ifade = PriceSimulatorJob.class.getMethod("recordPrices").getAnnotation(Scheduled.class).cron();
		LocalDateTime baslangic = LocalDateTime.of(2026, 12, 21, 10, 0);
		LocalDateTime bitis = baslangic.plusMinutes(5);

		assertThat(Stream.iterate(CronExpression.parse(ifade).next(baslangic), an -> !an.isAfter(bitis),
				CronExpression.parse(ifade)::next))
				.containsExactly(baslangic.plusMinutes(1), baslangic.plusMinutes(2), baslangic.plusMinutes(3),
						baslangic.plusMinutes(4), bitis);
	}
}
