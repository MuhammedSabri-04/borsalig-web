// P-6.2 – Piyasa servisi sözleşmesi
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoMarket;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.model.Market;

public interface IMarketService {

	// Piyasa şu an açık mı? Bu soruyu cevaplayan tek yer: liste, simülatör ve Faz 6'da emir bunu çağırır (FR-SIM-01).
	boolean isOpen(Market market);

	List<DtoMarket> list(boolean includePassive);

	DtoMarket create(DtoMarketIU request);

	DtoMarket update(Long id, DtoMarketIU request);

	void delete(Long id);
}
