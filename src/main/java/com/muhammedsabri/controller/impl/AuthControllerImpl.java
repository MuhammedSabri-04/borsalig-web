// P-5.7 – Kayıt, giriş ve çıkış adresleri
package com.muhammedsabri.controller.impl;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IAuthController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoAuth;
import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoRegisterIU;
import com.muhammedsabri.service.IAuthService;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// @SecurityRequirements (boş): Swagger'da bu iki adres token istemez olarak görünür. Asıl kural SecurityConfig'te.
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthControllerImpl extends RestBaseController implements IAuthController {

	private final IAuthService authService;

	@Override
	@PostMapping("/register")
	@SecurityRequirements
	public RootEntity<DtoAuth> register(@Valid @RequestBody DtoRegisterIU request) {
		return ok(authService.register(request));
	}

	@Override
	@PostMapping("/login")
	@SecurityRequirements
	public RootEntity<DtoAuth> login(@Valid @RequestBody DtoLoginIU request) {
		return ok(authService.login(request));
	}

	// Sunucuda oturum yok, silinecek bir şey de yok: token'ı istemci siler (S7). Token süresi dolana kadar geçerli
	// kalır. Tokensız çıkış isteğini SecurityConfig 401 ile durdurur (FR-AUTH-15).
	@Override
	@PostMapping("/logout")
	public RootEntity<Void> logout() {
		return ok(null);
	}
}
