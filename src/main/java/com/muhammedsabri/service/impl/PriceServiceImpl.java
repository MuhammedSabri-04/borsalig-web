// P-6.3 – Fiyat değişikliği ve fiyat geçmişi, P-9.4 – alarm denetimi
package com.muhammedsabri.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.MarketEventTarget;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.PriceHistory;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PriceHistoryRepository;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.IPriceAlertService;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.PriceGenerator;

import lombok.RequiredArgsConstructor;

// Değişen fiyat için save çağrılmaz: transaction içinde okunan entity'deki değişikliği Hibernate kendisi yazar.
// Fiyatı değiştiren her metot sonunda checkAlerts'i çağırır, yoksa hedefe ulaşan alarm çalmaz (FR-ALR-02).
@Service
@RequiredArgsConstructor
public class PriceServiceImpl implements IPriceService {

	private final InstrumentRepository instrumentRepository;
	private final PriceHistoryRepository priceHistoryRepository;
	private final MarketRepository marketRepository;
	private final SectorRepository sectorRepository;
	private final IMarketService marketService;
	private final IPriceAlertService priceAlertService;
	private final PriceGenerator priceGenerator;
	private final Clock clock;

	@Override
	@Transactional
	public void simulateStep() {
		List<Instrument> changed = new ArrayList<>();
		for (Instrument instrument : instrumentRepository.lockActive(null, null)) {
			if (marketService.isOpen(instrument.getMarket())) {
				instrument.setCurrentPrice(priceGenerator.next(instrument.getCurrentPrice()));
				changed.add(instrument);
			}
		}
		// Varlık başına değil, adım başına tek sorgu.
		priceAlertService.checkAlerts(changed);
	}

	@Override
	@Transactional
	public void recordHistory() {
		writeHistory(instrumentRepository.findByActiveTrueOrderById());
	}

	// Piyasanın açık olup olmadığına bakılmaz: olay kapalı piyasada da fiyatı hemen değiştirir (FR-SIM-08).
	@Override
	@Transactional
	public DtoMarketEvent applyMarketEvent(DtoMarketEventIU request) {
		if (request.percent().signum() == 0) {
			throw new FieldValidationException("percent", "Yüzde 0 olamaz");
		}
		List<Instrument> instruments = lockTarget(request.targetType(), request.targetId());
		// −5 → 0,95 ile çarp. movePointLeft(2) 100'e tam bölmedir, yuvarlama yapmaz.
		BigDecimal factor = BigDecimal.ONE.add(request.percent().movePointLeft(2));
		for (Instrument instrument : instruments) {
			BigDecimal price = instrument.getCurrentPrice().multiply(factor).setScale(4, RoundingMode.HALF_UP);
			instrument.setCurrentPrice(price.max(PriceGenerator.MIN_PRICE));
		}
		writeHistory(instruments);
		priceAlertService.checkAlerts(instruments);
		return new DtoMarketEvent(instruments.size());
	}

	@Override
	@Transactional
	public void setPrice(String symbol, BigDecimal price) {
		Instrument instrument = instrumentRepository.findBySymbol(symbol)
				.orElseThrow(() -> notFound("Varlık bulunamadı"));
		instrument.setCurrentPrice(price);
		recordPrice(instrument);
		priceAlertService.checkAlerts(List.of(instrument));
	}

	@Override
	@Transactional
	public void recordPrice(Instrument instrument) {
		writeHistory(List.of(instrument));
	}

	private List<Instrument> lockTarget(MarketEventTarget type, Long id) {
		if (type == MarketEventTarget.MARKET) {
			if (!marketRepository.existsById(id)) {
				throw notFound("Piyasa bulunamadı");
			}
			return instrumentRepository.lockActive(id, null);
		}
		if (!sectorRepository.existsById(id)) {
			throw notFound("Sektör bulunamadı");
		}
		return instrumentRepository.lockActive(null, id);
	}

	// Aynı anda yazılan kayıtların zamanı da aynıdır.
	private void writeHistory(List<Instrument> instruments) {
		LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
		priceHistoryRepository.saveAll(instruments.stream().map(instrument -> toHistory(instrument, now)).toList());
	}

	private PriceHistory toHistory(Instrument instrument, LocalDateTime recordedAt) {
		PriceHistory history = new PriceHistory();
		history.setInstrument(instrument);
		history.setPrice(instrument.getCurrentPrice());
		history.setRecordedAt(recordedAt);
		return history;
	}

	private BaseException notFound(String message) {
		return new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, message));
	}
}
