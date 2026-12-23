// P-6.6 – Test adresleri sözleşmesi, P-7.5 – bekleyen emirler, P-8.5 – ligi bitirme
package com.muhammedsabri.controller;

import java.time.LocalDateTime;

import com.muhammedsabri.dto.DtoTestClock;
import com.muhammedsabri.dto.DtoTestPriceIU;

public interface ITestSupportController {

	RootEntity<Void> setPrice(String symbol, DtoTestPriceIU request);

	// now verilmezse gerçek saate dönülür.
	RootEntity<DtoTestClock> setClock(LocalDateTime now);

	RootEntity<Void> processPendingOrders();

	RootEntity<Void> finishLeague(Long id);
}
