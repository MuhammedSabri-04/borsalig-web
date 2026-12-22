// P-6.4 – Varlık listesi, detayı, fiyat geçmişi ve yönetimi
package com.muhammedsabri.controller.impl;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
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

import com.muhammedsabri.controller.IInstrumentController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoInstrument;
import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentFilterIU;
import com.muhammedsabri.dto.DtoInstrumentUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPrice;
import com.muhammedsabri.dto.DtoPriceQueryIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IInstrumentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class InstrumentControllerImpl extends RestBaseController implements IInstrumentController {

	private final IInstrumentService instrumentService;

	// Pasif varlığı sadece onu yeniden açabilecek veya silebilecek kullanıcı listeleyebilir (FR-MKT-03).
	@Override
	@GetMapping("/instruments")
	public RootEntity<DtoPage<DtoInstrument>> search(@Valid @ParameterObject DtoInstrumentFilterIU filter,
			@Valid @ParameterObject DtoPageIU page, @AuthenticationPrincipal User currentUser) {
		boolean canSeeInactive = currentUser.hasPermission("INSTRUMENT_UPDATE")
				|| currentUser.hasPermission("INSTRUMENT_DELETE");
		return ok(instrumentService.search(filter, page, canSeeInactive));
	}

	@Override
	@GetMapping("/instruments/{id}")
	public RootEntity<DtoInstrument> get(@PathVariable Long id) {
		return ok(instrumentService.get(id));
	}

	@Override
	@GetMapping("/instruments/{id}/prices")
	public RootEntity<List<DtoPrice>> prices(@PathVariable Long id, @Valid @ParameterObject DtoPriceQueryIU query) {
		return ok(instrumentService.prices(id, query.limit()));
	}

	@Override
	@PostMapping("/admin/instruments")
	@PreAuthorize("hasAuthority('INSTRUMENT_CREATE')")
	public RootEntity<DtoInstrument> create(@Valid @RequestBody DtoInstrumentCreateIU request) {
		return ok(instrumentService.create(request));
	}

	@Override
	@PutMapping("/admin/instruments/{id}")
	@PreAuthorize("hasAuthority('INSTRUMENT_UPDATE')")
	public RootEntity<DtoInstrument> update(@PathVariable Long id, @Valid @RequestBody DtoInstrumentUpdateIU request) {
		return ok(instrumentService.update(id, request));
	}

	@Override
	@DeleteMapping("/admin/instruments/{id}")
	@PreAuthorize("hasAuthority('INSTRUMENT_DELETE')")
	public RootEntity<Void> delete(@PathVariable Long id) {
		instrumentService.delete(id);
		return ok(null);
	}
}
