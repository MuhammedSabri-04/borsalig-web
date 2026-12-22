// P-6.2 – Sektör listesi ve yönetimi
package com.muhammedsabri.controller.impl;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.ISectorController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoSector;
import com.muhammedsabri.dto.DtoSectorIU;
import com.muhammedsabri.service.ISectorService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Sektörün ayrı yetki kodu yoktur, piyasa yönetimiyle aynı kodu ister (FR-MKT-09).
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SectorControllerImpl extends RestBaseController implements ISectorController {

	private final ISectorService sectorService;

	@Override
	@GetMapping("/sectors")
	public RootEntity<List<DtoSector>> list() {
		return ok(sectorService.list());
	}

	@Override
	@PostMapping("/admin/sectors")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<DtoSector> create(@Valid @RequestBody DtoSectorIU request) {
		return ok(sectorService.create(request));
	}

	@Override
	@PutMapping("/admin/sectors/{id}")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<DtoSector> update(@PathVariable Long id, @Valid @RequestBody DtoSectorIU request) {
		return ok(sectorService.update(id, request));
	}

	@Override
	@DeleteMapping("/admin/sectors/{id}")
	@PreAuthorize("hasAuthority('MARKET_MANAGE')")
	public RootEntity<Void> delete(@PathVariable Long id) {
		sectorService.delete(id);
		return ok(null);
	}
}
