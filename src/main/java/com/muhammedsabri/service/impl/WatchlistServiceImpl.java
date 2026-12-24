// P-9.1 – İzleme listesi yönetimi
package com.muhammedsabri.service.impl;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoWatchlist;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Watchlist;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.repository.WatchlistRepository;
import com.muhammedsabri.service.IWatchlistService;

import lombok.RequiredArgsConstructor;

// Ad çakışmasındaki 409 kalıbı SectorServiceImpl ile aynıdır.
@Service
@RequiredArgsConstructor
public class WatchlistServiceImpl implements IWatchlistService {

	private final WatchlistRepository watchlistRepository;
	private final InstrumentRepository instrumentRepository;
	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public List<DtoWatchlist> list(Long userId) {
		return watchlistRepository.findByUserIdOrderById(userId).stream().map(DtoWatchlist::from).toList();
	}

	@Override
	@Transactional
	public DtoWatchlist create(Long userId, DtoWatchlistIU request) {
		if (watchlistRepository.existsByUserIdAndName(userId, request.name())) {
			throw nameTaken();
		}
		Watchlist watchlist = new Watchlist();
		watchlist.setUser(userRepository.getReferenceById(userId));
		return save(watchlist, request.name());
	}

	@Override
	@Transactional
	public DtoWatchlist rename(Long userId, Long watchlistId, DtoWatchlistIU request) {
		Watchlist watchlist = lockOwned(watchlistId, userId);
		if (watchlistRepository.existsByUserIdAndNameAndIdNot(userId, request.name(), watchlistId)) {
			throw nameTaken();
		}
		return save(watchlist, request.name());
	}

	// Listedeki kayıtlar da silinir, varlıkların kendisine dokunulmaz (FR-WCH-04).
	@Override
	@Transactional
	public void delete(Long userId, Long watchlistId) {
		watchlistRepository.delete(lockOwned(watchlistId, userId));
	}

	// Pasif varlık da eklenebilir (S15). Değişiklik commit'te yazılır, save gerekmez.
	@Override
	@Transactional
	public DtoWatchlist addItem(Long userId, Long watchlistId, DtoWatchlistItemIU request) {
		Watchlist watchlist = lockOwned(watchlistId, userId);
		Instrument instrument = instrumentRepository.findById(request.instrumentId())
				.orElseThrow(() -> notFound("Varlık bulunamadı"));
		if (contains(watchlist, instrument.getId())) {
			throw new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu varlık listede zaten var"));
		}
		watchlist.getInstruments().add(instrument);
		return DtoWatchlist.from(watchlist);
	}

	@Override
	@Transactional
	public void removeItem(Long userId, Long watchlistId, Long instrumentId) {
		Watchlist watchlist = lockOwned(watchlistId, userId);
		if (!contains(watchlist, instrumentId)) {
			throw notFound("Bu varlık listede yok");
		}
		watchlist.getInstruments().removeIf(instrument -> instrument.getId().equals(instrumentId));
	}

	// Varlıklar kilitten SONRA okunur (LAZY): kilidi beklerken liste değişmiş ya da silinmiş olabilir.
	private Watchlist lockOwned(Long watchlistId, Long userId) {
		Watchlist watchlist = watchlistRepository.findByIdForUpdate(watchlistId)
				.orElseThrow(() -> notFound("İzleme listesi bulunamadı"));
		if (!watchlist.getUser().getId().equals(userId)) {
			throw new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null));
		}
		return watchlist;
	}

	private DtoWatchlist save(Watchlist watchlist, String name) {
		watchlist.setName(name);
		try {
			watchlistRepository.saveAndFlush(watchlist);
		} catch (DataIntegrityViolationException e) {
			// Aynı adla aynı anda gelen iki istek yukarıdaki kontrolü birlikte geçebilir, ikincisini veritabanı durdurur.
			throw nameTaken();
		}
		return DtoWatchlist.from(watchlist);
	}

	private static boolean contains(Watchlist watchlist, Long instrumentId) {
		return watchlist.getInstruments().stream().anyMatch(instrument -> instrument.getId().equals(instrumentId));
	}

	private BaseException notFound(String message) {
		return new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, message));
	}

	private BaseException nameTaken() {
		return new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu adla bir listeniz var"));
	}
}
