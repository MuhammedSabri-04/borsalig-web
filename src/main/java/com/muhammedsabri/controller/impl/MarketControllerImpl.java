// P-6.2 – Piyasa listesi ve yönetimi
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

import com.muhammedsabri.controller.IMarketController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoMarket;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IMarketService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Okuma giriş yapmış herkese açıktır. Yönetim adresleri rol adına değil yetki koduna bakar (NFR-SEC-08).
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MarketControllerImpl extends RestBaseController implements IMarketController {

	private final IMarketService marketService;

	// Pasif piyasayı sadece onu yeniden açabilecek kullanıcı görür (FR-MKT-01).
	@Override
	@GetMapping("/markets")
	public RootEntity<List<DtoMarket>> list(@AuthenticationPrincipal User currentUser) {
		return ok(marketService.list(currentUser.hasPermission("MARKET_MANAGE")));
	}

	@Override
	@PostMapping("/admin/markets")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<DtoMarket> create(@Valid @RequestBody DtoMarketIU request) {
		return ok(marketService.create(request));
	}

	@Override
	@PutMapping("/admin/markets/{id}")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<DtoMarket> update(@PathVariable Long id, @Valid @RequestBody DtoMarketIU request) {
		return ok(marketService.update(id, request));
	}

	@Override
	@DeleteMapping("/admin/markets/{id}")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<Void> delete(@PathVariable Long id) {
		marketService.delete(id);
		return ok(null);
	}
}
