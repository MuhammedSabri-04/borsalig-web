// P-9.1 – İzleme listesi adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoWatchlist;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.model.User;

public interface IWatchlistController {

	RootEntity<List<DtoWatchlist>> list(User currentUser);

	RootEntity<DtoWatchlist> create(DtoWatchlistIU request, User currentUser);

	RootEntity<DtoWatchlist> rename(Long id, DtoWatchlistIU request, User currentUser);

	RootEntity<Void> delete(Long id, User currentUser);

	RootEntity<DtoWatchlist> addItem(Long id, DtoWatchlistItemIU request, User currentUser);

	RootEntity<Void> removeItem(Long id, Long instrumentId, User currentUser);
}
