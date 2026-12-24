// P-9.1 – İzleme listesi cevabı (FR-WCH-02)
package com.muhammedsabri.dto;

import java.util.Comparator;
import java.util.List;

import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Watchlist;

public record DtoWatchlist(Long id, String name, List<DtoWatchlistItem> items) {

	// Varlıklar LAZY'dir: bu metot transaction içinde, yani serviste çağrılır.
	public static DtoWatchlist from(Watchlist watchlist) {
		// Varlıklar Set'te sırasız durur. Sembol sırası, cevabın her istekte aynı olmasını sağlar.
		List<DtoWatchlistItem> items = watchlist.getInstruments().stream()
				.sorted(Comparator.comparing(Instrument::getSymbol))
				.map(DtoWatchlistItem::from)
				.toList();
		return new DtoWatchlist(watchlist.getId(), watchlist.getName(), items);
	}
}
