// P-6.7 – Simülatörü durdurma ve başlatma
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoSimulator;
import com.muhammedsabri.service.impl.SimulatorServiceImpl;

class SimulatorServiceImplTest {

	@Test
	@DisplayName("FR-SIM-09 / FR-SIM-10 başlangıç durumu ve adım aralığı ayardan gelir")
	void baslangicDurumu() {
		assertThat(new SimulatorServiceImpl(true, 5).status()).isEqualTo(new DtoSimulator(true, 5));
		assertThat(new SimulatorServiceImpl(false, 30).status()).isEqualTo(new DtoSimulator(false, 30));
	}

	@Test
	@DisplayName("FR-SIM-09 durmuşken durdurmak ve çalışırken başlatmak hata vermez, durum değişmez")
	void artArdaIkiKez() {
		SimulatorServiceImpl service = new SimulatorServiceImpl(true, 5);

		assertThat(service.pause().running()).isFalse();
		assertThat(service.pause().running()).isFalse();
		assertThat(service.isRunning()).isFalse();

		assertThat(service.resume().running()).isTrue();
		assertThat(service.resume().running()).isTrue();
		assertThat(service.isRunning()).isTrue();
	}
}
