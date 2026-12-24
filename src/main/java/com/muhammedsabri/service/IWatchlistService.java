// P-9.1 – İzleme listesi servisi sözleşmesi
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoWatchlist;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;

// Listeyi değiştiren her metot: liste yoksa 404, başkasınınsa 403 (FR-WCH-07).
public interface IWatchlistService {

	// Sadece kullanıcının kendi listeleri, oluşturulma sırasıyla.
	List<DtoWatchlist> list(Long userId);

	// Aynı kullanıcının aynı adlı iki listesi olmaz (409). Ad değiştirmede de geçerlidir.
	DtoWatchlist create(Long userId, DtoWatchlistIU request);

	DtoWatchlist rename(Long userId, Long watchlistId, DtoWatchlistIU request);

	void delete(Long userId, Long watchlistId);

	DtoWatchlist addItem(Long userId, Long watchlistId, DtoWatchlistItemIU request);

	void removeItem(Long userId, Long watchlistId, Long instrumentId);
}
