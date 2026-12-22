// P-5.10 – Yetki mekanizmasını denemek için sadece testte var olan controller
package com.muhammedsabri.support;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Yetki koduyla korunan gerçek endpoint'ler Faz 5'ten itibaren yazılacak. O zamana kadar @PreAuthorize bununla denenir.
// src/test altında olduğu için jar'a ve canlıya girmez.
// @TestComponent: uygulama bütün com.muhammedsabri'yi tarar; bu anotasyon sayesinde sadece @Import eden test görür.
@TestComponent
@RestController
@RequestMapping("/api/v1/probe")
public class PermissionProbeController {

	@GetMapping("/order")
	@PreAuthorize("hasAuthority('ORDER_CREATE')")
	public String order() {
		return "ok";
	}

	@GetMapping("/report")
	@PreAuthorize("hasAuthority('REPORT_READ')")
	public String report() {
		return "ok";
	}

	@GetMapping("/boom")
	public String boom() {
		throw new IllegalStateException("gizli-ic-detay");
	}
}
