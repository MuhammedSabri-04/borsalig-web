// P-5.10 – Beklenmeyen hatayı denemek için sadece testte var olan controller
package com.muhammedsabri.support;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Gerçek adreslerin hiçbiri bilerek hata fırlatmaz, 500 cevabı bununla denenir. Yetki denemeleri gerçek adreslere geçti.
// src/test altında olduğu için jar'a ve canlıya girmez.
// @TestComponent: uygulama bütün com.muhammedsabri'yi tarar; bu anotasyon sayesinde sadece @Import eden test görür.
@TestComponent
@RestController
@RequestMapping("/api/v1/probe")
public class PermissionProbeController {

	@GetMapping("/boom")
	public String boom() {
		throw new IllegalStateException("gizli-ic-detay");
	}
}
