// P-6.6 – Testin fiyatı ve saati belirlediği adresler, P-7.5 – kuyruğu çalıştırdığı, P-8.5 – ligi bitirdiği adres
package com.muhammedsabri.controller.impl;

import java.time.LocalDateTime;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.config.MutableClock;
import com.muhammedsabri.controller.ITestSupportController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoTestClock;
import com.muhammedsabri.dto.DtoTestPriceIU;
import com.muhammedsabri.service.ILeagueService;
import com.muhammedsabri.service.IOrderQueueService;
import com.muhammedsabri.service.IPriceService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// @Profile: canlıda bu controller HİÇ oluşmaz, adresleri 404 döner (NFR-SEC-04). Bu satır silinirse canlıda giriş
// yapmış herkes fiyatı ve saati değiştirebilirdi; LiveProfileTest bunu yakalar.
// Yetki kodu istenmez: Selenium testi ve AI ajanı hangi rolle girerse girsin fiyatı ve saati ayarlayabilsin.
@RestController
@RequestMapping("/api/test")
@Profile({ "test", "ci" })
@RequiredArgsConstructor
public class TestSupportControllerImpl extends RestBaseController implements ITestSupportController {

	private final IPriceService priceService;
	private final IOrderQueueService orderQueueService;
	private final ILeagueService leagueService;
	private final MutableClock clock;

	@Override
	@PostMapping("/prices/{symbol}")
	public RootEntity<Void> setPrice(@PathVariable String symbol, @Valid @ParameterObject DtoTestPriceIU request) {
		priceService.setPrice(symbol, request.price());
		return ok(null);
	}

	// Saat ileri alınırsa 24 saati dolan token'lar 401 olur, test yeniden giriş yapar.
	@Override
	@PostMapping("/clock")
	public RootEntity<DtoTestClock> setClock(
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime now) {
		if (now == null) {
			clock.reset();
		} else {
			clock.set(now);
		}
		return ok(new DtoTestClock(LocalDateTime.now(clock)));
	}

	// Canlıda OrderQueueJob'un 5 saniyede bir yaptığı iş: test beklemeden kendisi çalıştırır (NFR-TST-03).
	@Override
	@PostMapping("/orders/process-pending")
	public RootEntity<Void> processPendingOrders() {
		orderQueueService.processPending();
		return ok(null);
	}

	// Canlıda LeagueFinishJob'un yaptığı iş. Süresi dolmamış, süren ligi de bitirir (FR-LGE-19).
	@Override
	@PostMapping("/leagues/{id}/finish")
	public RootEntity<Void> finishLeague(@PathVariable Long id) {
		leagueService.finish(id);
		return ok(null);
	}
}
