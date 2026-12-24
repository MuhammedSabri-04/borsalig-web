// P-10.3 – Rol ve yetki yönetimi
package com.muhammedsabri.controller.impl;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IRoleController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoPermission;
import com.muhammedsabri.dto.DtoRole;
import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.service.IRoleService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Dört rol sabittir, rol ekleme ve silme adresi yok (S9).
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class RoleControllerImpl extends RestBaseController implements IRoleController {

	private final IRoleService roleService;

	@Override
	@GetMapping("/roles")
	@PreAuthorize("hasAuthority('ROLE_MANAGE')")
	public RootEntity<List<DtoRole>> listRoles() {
		return ok(roleService.listRoles());
	}

	@Override
	@GetMapping("/permissions")
	@PreAuthorize("hasAuthority('ROLE_MANAGE')")
	public RootEntity<List<DtoPermission>> listPermissions() {
		return ok(roleService.listPermissions());
	}

	@Override
	@PutMapping("/roles/{id}/permissions")
	@PreAuthorize("hasAuthority('ROLE_MANAGE')")
	public RootEntity<DtoRole> updatePermissions(@PathVariable Long id,
			@Valid @RequestBody DtoRolePermissionsIU request) {
		return ok(roleService.updatePermissions(id, request));
	}
}
