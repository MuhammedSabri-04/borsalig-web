// P-10.2 – Kullanıcı yönetimi servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoAdminUser;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserFilterIU;
import com.muhammedsabri.dto.DtoUserRoleIU;

// Admin'in başkalarının hesabı üzerindeki işlemleri. Kullanıcının kendi hesabı IUserService'tedir.
public interface IUserAdminService {

	DtoPage<DtoAdminUser> list(DtoUserFilterIU filter, DtoPageIU page);

	DtoAdminUser get(Long userId);

	DtoAdminUser create(DtoUserCreateIU request);

	DtoAdminUser changeRole(Long currentUserId, Long userId, DtoUserRoleIU request);

	DtoAdminUser setActive(Long currentUserId, Long userId, DtoUserActiveIU request);

	void delete(Long currentUserId, Long userId);
}
