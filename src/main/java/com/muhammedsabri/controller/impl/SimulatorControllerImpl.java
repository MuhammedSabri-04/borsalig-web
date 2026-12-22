// P-6.5 – Simülatörü durdurma, başlatma ve piyasa olayı
package com.muhammedsabri.controller.impl;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.ISimulatorController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.DtoSimulator;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.ISimulatorService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class SimulatorControllerImpl extends RestBaseController implements ISimulatorController {

	private final ISimulatorService simulatorService;
	private final IPriceService priceService;

	@Override
	@GetMapping("/simulator")
	@PreAuthorize("hasAuthority('MARKET_EVENT_TRIGGER')")
	public RootEntity<DtoSimulator> status() {
		return ok(simulatorService.status());
	}

	@Override
	@PostMapping("/simulator/pause")
	@PreAuthorize("hasAuthority('MARKET_EVENT_TRIGGER')")
	public RootEntity<DtoSimulator> pause() {
		return ok(simulatorService.pause());
	}

	@Override
	@PostMapping("/simulator/resume")
	@PreAuthorize("hasAuthority('MARKET_EVENT_TRIGGER')")
	public RootEntity<DtoSimulator> resume() {
		return ok(simulatorService.resume());
	}

	@Override
	@PostMapping("/market-events")
	@PreAuthorize("hasAuthority('MARKET_EVENT_TRIGGER')")
	public RootEntity<DtoMarketEvent> applyMarketEvent(@Valid @RequestBody DtoMarketEventIU request) {
		return ok(priceService.applyMarketEvent(request));
	}
}
