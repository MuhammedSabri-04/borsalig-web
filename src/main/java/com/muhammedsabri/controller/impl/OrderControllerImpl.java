// P-7.3 – Emir verme
package com.muhammedsabri.controller.impl;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IOrderController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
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
}
