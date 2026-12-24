// P-9.3 – Fiyat alarmı kurma, listeleme ve silme
package com.muhammedsabri.controller.impl;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IPriceAlertController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IPriceAlertService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Düzenleme ve yeniden etkinleştirme adresi yok: tetiklenen alarmın yerine yenisi kurulur (FR-ALR-04).
@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class PriceAlertControllerImpl extends RestBaseController implements IPriceAlertController {

	private final IPriceAlertService priceAlertService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('ALERT_MANAGE')")
	public RootEntity<DtoPage<DtoAlert>> list(@Valid @ParameterObject DtoPageIU page,
			@AuthenticationPrincipal User currentUser) {
		return ok(priceAlertService.list(currentUser.getId(), page));
	}

	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('ALERT_MANAGE')")
	public RootEntity<DtoAlert> create(@Valid @RequestBody DtoAlertIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(priceAlertService.create(currentUser.getId(), request));
	}

	@Override
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('ALERT_MANAGE')")
	public RootEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		priceAlertService.delete(currentUser.getId(), id);
		return ok(null);
	}
}
