// P-7.3 – Emir verme, P-7.4 – liste ve iptal
package com.muhammedsabri.controller.impl;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IOrderController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.dto.DtoOrderQueryIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IOrderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderControllerImpl extends RestBaseController implements IOrderController {

	private final IOrderService orderService;

	// Hemen gerçekleşen de kuyruğa giren de 200 döner, istemci status alanına bakar (FILLED / PENDING).
	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('ORDER_CREATE')")
	public RootEntity<DtoOrder> createOrder(@Valid @RequestBody DtoOrderIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(orderService.createOrder(currentUser.getId(), request));
	}

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('PORTFOLIO_READ')")
	public RootEntity<DtoPage<DtoOrder>> list(@Valid @ParameterObject DtoOrderQueryIU query,
			@Valid @ParameterObject DtoPageIU page, @AuthenticationPrincipal User currentUser) {
		return ok(orderService.list(currentUser.getId(), query.portfolioId(), page));
	}

	@Override
	@PostMapping("/{id}/cancel")
	@PreAuthorize("hasAuthority('ORDER_CANCEL')")
	public RootEntity<DtoOrder> cancel(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		return ok(orderService.cancel(currentUser.getId(), id));
	}
}
