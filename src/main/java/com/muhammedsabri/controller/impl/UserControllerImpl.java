// P-5.7 – Kullanıcının kendi hesabı
package com.muhammedsabri.controller.impl;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IUserController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IUserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// @AuthenticationPrincipal: JwtAuthenticationFilter'ın token'dan bulduğu kullanıcı. Servise sadece id'si verilir;
// nesnenin kendisi transaction dışında yüklendiği için üzerindeki değişiklik veritabanına yazılmaz.
// @PreAuthorize yok: bu adresler rolden bağımsız, giriş yapmış herkesindir.
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class UserControllerImpl extends RestBaseController implements IUserController {

	private final IUserService userService;

	@Override
	@GetMapping
	public RootEntity<DtoUser> getMe(@AuthenticationPrincipal User currentUser) {
		return ok(userService.getMe(currentUser.getId()));
	}

	@Override
	@PutMapping
	public RootEntity<DtoUser> updateMe(@AuthenticationPrincipal User currentUser,
			@Valid @RequestBody DtoProfileIU request) {
		return ok(userService.updateProfile(currentUser.getId(), request));
	}

	@Override
	@PutMapping("/password")
	public RootEntity<Void> changePassword(@AuthenticationPrincipal User currentUser,
			@Valid @RequestBody DtoPasswordIU request) {
		userService.changePassword(currentUser.getId(), request);
		return ok(null);
	}
}
