// P-10.3 – Rol ve yetki adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoPermission;
import com.muhammedsabri.dto.DtoRole;
import com.muhammedsabri.dto.DtoRolePermissionsIU;

public interface IRoleController {

	RootEntity<List<DtoRole>> listRoles();

	RootEntity<List<DtoPermission>> listPermissions();

	RootEntity<DtoRole> updatePermissions(Long id, DtoRolePermissionsIU request);
}
