// P-10.2 – Kullanıcı yönetimi
package com.muhammedsabri.controller.impl;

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

import com.muhammedsabri.controller.IUserAdminController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoAdminUser;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserFilterIU;
import com.muhammedsabri.dto.DtoUserRoleIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IUserAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// currentUser: Admin'in kendi hesabını kapatmasını ve rolünü değiştirmesini servis bununla engeller (FR-USR-06).
@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class UserAdminControllerImpl extends RestBaseController implements IUserAdminController {

	private final IUserAdminService userAdminService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('USER_READ')")
	public RootEntity<DtoPage<DtoAdminUser>> list(@Valid @ParameterObject DtoUserFilterIU filter,
			@Valid @ParameterObject DtoPageIU page) {
		return ok(userAdminService.list(filter, page));
	}

	@Override
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_READ')")
	public RootEntity<DtoAdminUser> get(@PathVariable Long id) {
		return ok(userAdminService.get(id));
	}

	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('USER_CREATE')")
	public RootEntity<DtoAdminUser> create(@Valid @RequestBody DtoUserCreateIU request) {
		return ok(userAdminService.create(request));
	}

	@Override
	@PutMapping("/{id}/role")
	@PreAuthorize("hasAuthority('USER_UPDATE')")
	public RootEntity<DtoAdminUser> changeRole(@PathVariable Long id, @Valid @RequestBody DtoUserRoleIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(userAdminService.changeRole(currentUser.getId(), id, request));
	}

	@Override
	@PutMapping("/{id}/active")
	@PreAuthorize("hasAuthority('USER_UPDATE')")
	public RootEntity<DtoAdminUser> setActive(@PathVariable Long id, @Valid @RequestBody DtoUserActiveIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(userAdminService.setActive(currentUser.getId(), id, request));
	}

	@Override
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_DELETE')")
	public RootEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		userAdminService.delete(currentUser.getId(), id);
		return ok(null);
	}
}
