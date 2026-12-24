// P-9.3 – Fiyat alarmı adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;

public interface IPriceAlertController {

	RootEntity<DtoPage<DtoAlert>> list(DtoPageIU page, User currentUser);

	RootEntity<DtoAlert> create(DtoAlertIU request, User currentUser);

	RootEntity<Void> delete(Long id, User currentUser);
}
