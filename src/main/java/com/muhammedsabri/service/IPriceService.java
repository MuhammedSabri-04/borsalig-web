// P-6.3 – Fiyat servisi sözleşmesi
package com.muhammedsabri.service;

import java.math.BigDecimal;

import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.model.Instrument;

// Fiyatı değiştiren tek yer. Tek istisna, yeni varlığın başlangıç fiyatıdır (IInstrumentService.create).
public interface IPriceService {

	// Simülatörün bir adımı: açık piyasalardaki aktif varlıkların fiyatını oynatır, geçmişe yazmaz.
	void simulateStep();

	// Dakikalık kayıt: her aktif varlığın o anki fiyatını geçmişe yazar, piyasası kapalı olsa da.
	void recordHistory();

	DtoMarketEvent applyMarketEvent(DtoMarketEventIU request);

	// Fiyatı testin belirlemesi için, sadece /api/test/prices çağırır (NFR-TST-01).
	void setPrice(String symbol, BigDecimal price);

	void recordPrice(Instrument instrument);
}
