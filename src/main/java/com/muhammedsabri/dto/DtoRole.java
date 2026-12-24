// P-10.3 – Rol ve yetki kodları (FR-ROLE-01)
package com.muhammedsabri.dto;

import java.util.List;

import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;

// Kodlar DtoUser'daki gibi alfabetiktir: Set sırasızdır, cevap her istekte aynı olsun.
public record DtoRole(Long id, RoleName name, List<String> permissions) {

	public static DtoRole from(Role role) {
		return new DtoRole(role.getId(), role.getName(),
				role.getPermissions().stream().map(Permission::getCode).sorted().toList());
	}
}
