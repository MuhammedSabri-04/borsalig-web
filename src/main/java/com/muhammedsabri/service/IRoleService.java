// P-10.3 – Rol ve yetki servisi sözleşmesi
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoPermission;
import com.muhammedsabri.dto.DtoRole;
import com.muhammedsabri.dto.DtoRolePermissionsIU;

public interface IRoleService {

	List<DtoRole> listRoles();

	List<DtoPermission> listPermissions();

	DtoRole updatePermissions(Long roleId, DtoRolePermissionsIU request);
}
