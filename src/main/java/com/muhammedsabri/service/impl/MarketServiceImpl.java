// P-6.2 – Piyasa yönetimi ve piyasa saatleri
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoMarket;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.service.IMarketService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MarketServiceImpl implements IMarketService {

	private final MarketRepository marketRepository;
	private final Clock clock;

	// Clock İstanbul saatindedir (AppConfig), piyasa saatleri de. Sunucu UTC'de çalışsa bile sonuç değişmez.
	@Override
	public boolean isOpen(Market market) {
		if (!market.isActive()) {
			return false;
		}
		LocalDateTime now = LocalDateTime.now(clock);
		boolean weekend = now.getDayOfWeek() == DayOfWeek.SATURDAY || now.getDayOfWeek() == DayOfWeek.SUNDAY;
		if (weekend && !market.isWeekendOpen()) {
			return false;
		}
		// Açılış ve kapanış aynıysa piyasa gün boyu açıktır (CRYPTO, FX).
		if (market.getOpenTime().equals(market.getCloseTime())) {
			return true;
		}
		// Açılış anı dahil, kapanış anı hariç: 10:00:00 açık, 18:00:00 kapalı.
		LocalTime time = now.toLocalTime();
		return !time.isBefore(market.getOpenTime()) && time.isBefore(market.getCloseTime());
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoMarket> list(boolean includePassive) {
		List<Market> markets = includePassive ? marketRepository.findAllByOrderById()
				: marketRepository.findByActiveTrueOrderById();
		return markets.stream().map(this::toDto).toList();
	}

	@Override
	@Transactional
	public DtoMarket create(DtoMarketIU request) {
		checkHours(request);
		if (marketRepository.existsByCode(request.code())) {
			throw codeTaken();
		}
		return save(new Market(), request);
	}

	@Override
	@Transactional
	public DtoMarket update(Long id, DtoMarketIU request) {
		checkHours(request);
		Market market = find(id);
		if (marketRepository.existsByCodeAndIdNot(request.code(), id)) {
			throw codeTaken();
		}
		return save(market, request);
	}

	// Neye bağlı olduğunu tek tek sormayız: varlığı olan veya ligde kullanılan piyasanın silinmesini veritabanındaki
	// FK'ler (ON DELETE RESTRICT) engeller. flush olmasa hata commit'te, bu catch'in dışında çıkardı.
	@Override
	@Transactional
	public void delete(Long id) {
		Market market = find(id);
		try {
			marketRepository.delete(market);
			marketRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE,
					"Varlığı olan veya bir ligde kullanılan piyasa silinemez, pasifleştirebilirsiniz"));
		}
	}

	// Gece yarısını geçen aralık desteklenmez (FR-SIM-01). Eşitlik serbesttir: gün boyu açık demektir.
	private void checkHours(DtoMarketIU request) {
		if (request.closeTime().isBefore(request.openTime())) {
			throw new FieldValidationException("closeTime", "Kapanış saati açılış saatinden önce olamaz");
		}
	}

	private DtoMarket save(Market market, DtoMarketIU request) {
		market.setCode(request.code());
		market.setName(request.name().strip());
		market.setCurrency(request.currency());
		market.setOpenTime(request.openTime());
		market.setCloseTime(request.closeTime());
		market.setCommissionRate(request.commissionRate());
		market.setWeekendOpen(request.weekendOpen());
		market.setActive(request.active());
		try {
			marketRepository.saveAndFlush(market);
		} catch (DataIntegrityViolationException e) {
			// Aynı kodla aynı anda gelen iki istek yukarıdaki kontrolü birlikte geçebilir, ikincisini veritabanı durdurur.
			throw codeTaken();
		}
		return toDto(market);
	}

	private DtoMarket toDto(Market market) {
		return DtoMarket.from(market, isOpen(market));
	}

	private Market find(Long id) {
		return marketRepository.findById(id)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Piyasa bulunamadı")));
	}

	private BaseException codeTaken() {
		return new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu piyasa kodu kayıtlı"));
	}
}
