// P-6.5 – Simülatörün çalışıyor/durdu bilgisi
package com.muhammedsabri.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.muhammedsabri.dto.DtoSimulator;
import com.muhammedsabri.service.ISimulatorService;

// Durum bellekte tutulur: uygulama yeniden başlayınca simulator.enabled ayarındaki değere döner (FR-SIM-09).
// Fiyatı bu sınıf oynatmaz. PriceSimulatorJob her adımdan önce isRunning'i sorar.
@Service
public class SimulatorServiceImpl implements ISimulatorService {

	private final int intervalSeconds;

	// volatile: durdurma isteği ile zamanlanmış görev farklı iş parçacıklarında çalışır, görev değişikliği hemen görmeli.
	private volatile boolean running;

	public SimulatorServiceImpl(@Value("${simulator.enabled:false}") boolean enabled,
			@Value("${simulator.interval-seconds}") int intervalSeconds) {
		this.running = enabled;
		this.intervalSeconds = intervalSeconds;
	}

	@Override
	public DtoSimulator status() {
		return new DtoSimulator(running, intervalSeconds);
	}

	@Override
	public DtoSimulator pause() {
		running = false;
		return status();
	}

	@Override
	public DtoSimulator resume() {
		running = true;
		return status();
	}

	@Override
	public boolean isRunning() {
		return running;
	}
}
