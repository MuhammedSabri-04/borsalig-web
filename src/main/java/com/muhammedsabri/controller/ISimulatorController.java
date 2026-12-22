// P-6.5 – Simülatör ve piyasa olayı adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.DtoSimulator;

public interface ISimulatorController {

	RootEntity<DtoSimulator> status();

	RootEntity<DtoSimulator> pause();

	RootEntity<DtoSimulator> resume();

	RootEntity<DtoMarketEvent> applyMarketEvent(DtoMarketEventIU request);
}
