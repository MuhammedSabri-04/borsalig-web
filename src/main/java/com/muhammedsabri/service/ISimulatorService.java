// P-6.5 – Simülatörü durdurma ve başlatma sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoSimulator;

public interface ISimulatorService {

	DtoSimulator status();

	// Durmuşken durdurmak ve çalışırken başlatmak hata vermez, durum değişmez (FR-SIM-09).
	DtoSimulator pause();

	DtoSimulator resume();

	boolean isRunning();
}
