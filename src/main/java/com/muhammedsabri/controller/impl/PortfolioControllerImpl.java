// P-7.2 – Portföy listesi, detayı ve işlem geçmişi
package com.muhammedsabri.controller.impl;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IPortfolioController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPortfolio;
import com.muhammedsabri.dto.DtoPortfolioSummary;
import com.muhammedsabri.dto.DtoTrade;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IPortfolioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// İki ayrı kontrol var: @PreAuthorize "portföy okuyabilir mi" (yetki), servis "bu portföy onun mu" (sahiplik).
@RestController
@RequestMapping("/api/v1/portfolios")
@RequiredArgsConstructor
public class PortfolioControllerImpl extends RestBaseController implements IPortfolioController {

	private final IPortfolioService portfolioService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('PORTFOLIO_READ')")
	public RootEntity<List<DtoPortfolioSummary>> list(@RequestParam(required = false) Long leagueId,
			@AuthenticationPrincipal User currentUser) {
		return ok(portfolioService.list(currentUser.getId(), leagueId));
	}

	@Override
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('PORTFOLIO_READ')")
	public RootEntity<DtoPortfolio> get(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		return ok(portfolioService.get(currentUser.getId(), id));
	}

	@Override
	@GetMapping("/{id}/trades")
	@PreAuthorize("hasAuthority('PORTFOLIO_READ')")
	public RootEntity<DtoPage<DtoTrade>> trades(@PathVariable Long id, @Valid @ParameterObject DtoPageIU page,
			@AuthenticationPrincipal User currentUser) {
		return ok(portfolioService.trades(currentUser.getId(), id, page));
	}
}
