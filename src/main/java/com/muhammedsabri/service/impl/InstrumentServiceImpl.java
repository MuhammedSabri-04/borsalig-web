// P-6.4 – Varlık arama, detay, fiyat geçmişi ve yönetim
package com.muhammedsabri.service.impl;

import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoInstrument;
import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentFilterIU;
import com.muhammedsabri.dto.DtoInstrumentUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPrice;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.Sector;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PriceHistoryRepository;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.IInstrumentService;
import com.muhammedsabri.service.IPriceService;

import lombok.RequiredArgsConstructor;

// Okumalar da @Transactional: open-in-view kapalı, piyasa ve sektör LAZY. 409 ve 422 kalıbı MarketServiceImpl ile aynı.
@Service
@RequiredArgsConstructor
public class InstrumentServiceImpl implements IInstrumentService {

	private final InstrumentRepository instrumentRepository;
	private final PriceHistoryRepository priceHistoryRepository;
	private final MarketRepository marketRepository;
	private final SectorRepository sectorRepository;
	private final IPriceService priceService;

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoInstrument> search(DtoInstrumentFilterIU filter, DtoPageIU page, boolean canSeeInactive) {
		Page<Instrument> found = instrumentRepository.search(filter.market(), filter.sector(), filter.q(),
				filter.includeInactive() && canSeeInactive, page.toPageable(Sort.by("symbol")));
		return DtoPage.from(found, DtoInstrument::from);
	}

	// Pasif varlık da döner (active: false): portföyünde o varlık olan kullanıcı detayını görebilmeli.
	@Override
	@Transactional(readOnly = true)
	public DtoInstrument get(Long id) {
		return DtoInstrument.from(find(id));
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoPrice> prices(Long id, int limit) {
		if (!instrumentRepository.existsById(id)) {
			throw notFound("Varlık bulunamadı");
		}
		// Son kayıtlar yeniden eskiye okunur (en yeni limit kadarı gelsin diye), sonra ters çevrilir.
		return priceHistoryRepository.findByInstrumentIdOrderByRecordedAtDescIdDesc(id, Limit.of(limit)).reversed()
				.stream().map(DtoPrice::from).toList();
	}

	@Override
	@Transactional
	public DtoInstrument create(DtoInstrumentCreateIU request) {
		// Locale.ROOT yazılmazsa Türkçe Windows'ta "sise" "SİSE" olurdu.
		String symbol = request.symbol().toUpperCase(Locale.ROOT);
		if (instrumentRepository.existsBySymbol(symbol)) {
			throw symbolTaken();
		}
		Market market = marketRepository.findById(request.marketId())
				.orElseThrow(() -> notFound("Piyasa bulunamadı"));
		Instrument instrument = new Instrument();
		instrument.setMarket(market);
		instrument.setSector(findSector(request.sectorId()));
		instrument.setSymbol(symbol);
		instrument.setName(request.name().strip());
		instrument.setCurrentPrice(request.initialPrice());
		try {
			instrumentRepository.saveAndFlush(instrument);
		} catch (DataIntegrityViolationException e) {
			// Aynı sembolle aynı anda gelen iki istek yukarıdaki kontrolü birlikte geçebilir.
			throw symbolTaken();
		}
		// Aynı transaction'da: varlık, fiyat geçmişindeki ilk kaydı olmadan kalamaz.
		priceService.recordPrice(instrument);
		return DtoInstrument.from(instrument);
	}

	// Değişiklikler commit'te yazılır (save gerekmez). Sadece değişen kolonlar yazıldığı için fiyata dokunmaz.
	@Override
	@Transactional
	public DtoInstrument update(Long id, DtoInstrumentUpdateIU request) {
		Instrument instrument = find(id);
		instrument.setSector(findSector(request.sectorId()));
		instrument.setName(request.name().strip());
		instrument.setActive(request.active());
		return DtoInstrument.from(instrument);
	}

	// Fiyat geçmişini veritabanı varlıkla birlikte siler (ON DELETE CASCADE), diğer ilişkiler silmeyi engeller.
	@Override
	@Transactional
	public void delete(Long id) {
		Instrument instrument = find(id);
		try {
			instrumentRepository.delete(instrument);
			instrumentRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE,
					"Emri, pozisyonu, alarmı veya izleme kaydı olan varlık silinemez, pasifleştirebilirsiniz"));
		}
	}

	private Instrument find(Long id) {
		return instrumentRepository.findById(id).orElseThrow(() -> notFound("Varlık bulunamadı"));
	}

	private Sector findSector(Long id) {
		return sectorRepository.findById(id).orElseThrow(() -> notFound("Sektör bulunamadı"));
	}

	private BaseException notFound(String message) {
		return new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, message));
	}

	private BaseException symbolTaken() {
		return new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu sembol kayıtlı"));
	}
}
