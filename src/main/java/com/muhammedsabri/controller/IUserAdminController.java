// P-10.2 – Kullanıcı yönetimi adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoAdminUser;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserFilterIU;
import com.muhammedsabri.dto.DtoUserRoleIU;
import com.muhammedsabri.model.User;

public interface IUserAdminController {

	RootEntity<DtoPage<DtoAdminUser>> list(DtoUserFilterIU filter, DtoPageIU page);

	RootEntity<DtoAdminUser> get(Long id);

	RootEntity<DtoAdminUser> create(DtoUserCreateIU request);

	RootEntity<DtoAdminUser> changeRole(Long id, DtoUserRoleIU request, User currentUser);

	RootEntity<DtoAdminUser> setActive(Long id, DtoUserActiveIU request, User currentUser);

	RootEntity<Void> delete(Long id, User currentUser);
}
