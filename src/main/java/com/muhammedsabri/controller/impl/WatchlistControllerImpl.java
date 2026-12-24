// P-9.1 – İzleme listesi oluşturma, listeleme, ad değiştirme, silme, varlık ekleme ve çıkarma
package com.muhammedsabri.controller.impl;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IWatchlistController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoWatchlist;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IWatchlistService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Yetki kodu "izleme listesi kullanabilir mi" sorusudur, "bu liste onun mu" sorusu serviste denetlenir (FR-WCH-07).
@RestController
@RequestMapping("/api/v1/watchlists")
@RequiredArgsConstructor
public class WatchlistControllerImpl extends RestBaseController implements IWatchlistController {

	private final IWatchlistService watchlistService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<List<DtoWatchlist>> list(@AuthenticationPrincipal User currentUser) {
		return ok(watchlistService.list(currentUser.getId()));
	}

	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<DtoWatchlist> create(@Valid @RequestBody DtoWatchlistIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(watchlistService.create(currentUser.getId(), request));
	}

	@Override
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<DtoWatchlist> rename(@PathVariable Long id, @Valid @RequestBody DtoWatchlistIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(watchlistService.rename(currentUser.getId(), id, request));
	}

	@Override
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		watchlistService.delete(currentUser.getId(), id);
		return ok(null);
	}

	@Override
	@PostMapping("/{id}/items")
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<DtoWatchlist> addItem(@PathVariable Long id, @Valid @RequestBody DtoWatchlistItemIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(watchlistService.addItem(currentUser.getId(), id, request));
	}

	@Override
	@DeleteMapping("/{id}/items/{instrumentId}")
	@PreAuthorize("hasAuthority('WATCHLIST_MANAGE')")
	public RootEntity<Void> removeItem(@PathVariable Long id, @PathVariable Long instrumentId,
			@AuthenticationPrincipal User currentUser) {
		watchlistService.removeItem(currentUser.getId(), id, instrumentId);
		return ok(null);
	}
}
