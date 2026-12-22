// P-6.5 – Fiyat simülatörünün zamanlanmış görevleri
package com.muhammedsabri.scheduled;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.ISimulatorService;

import lombok.RequiredArgsConstructor;

// test ve ci'da ayar false, bu bean hiç oluşmaz: fiyatı sadece test belirler (FR-SIM-07). Ayar yoksa da oluşmaz.
// Burada iş kuralı yok, sadece ne zaman çalışacağı var. try/catch de yok: hatayı Spring loglar, sonraki adım yine çalışır.
@Component
@ConditionalOnProperty(name = "simulator.enabled", havingValue = "true")
@RequiredArgsConstructor
public class PriceSimulatorJob {

	private final IPriceService priceService;
	private final ISimulatorService simulatorService;

	// fixedDelay: süre bir adım BİTİNCE sayılır. fixedRate'te veritabanı yavaşlarsa biriken adımlar art arda çalışırdı.
	@Scheduled(fixedDelayString = "${simulator.interval-seconds}", timeUnit = TimeUnit.SECONDS)
	public void step() {
		if (simulatorService.isRunning()) {
			priceService.simulateStep();
		}
	}

	// Her dakikanın 0. saniyesi. Simülatör durdurulmuşken de yazar: fiyat grafiğinde boşluk olmaz (FR-SIM-06).
	@Scheduled(cron = "0 * * * * *", zone = "Europe/Istanbul")
	public void recordPrices() {
		priceService.recordHistory();
	}
}
