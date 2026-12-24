// P-10.3 – Yetki kodu ve açıklaması (FR-ROLE-02)
package com.muhammedsabri.dto;

import com.muhammedsabri.model.Permission;

public record DtoPermission(String code, String description) {

	public static DtoPermission from(Permission permission) {
		return new DtoPermission(permission.getCode(), permission.getDescription());
	}
}
