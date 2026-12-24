// P-10.1 – Duyuru adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoAnnouncement;
import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;

public interface IAnnouncementController {

	RootEntity<DtoPage<DtoAnnouncement>> list(DtoPageIU page);

	RootEntity<DtoAnnouncement> create(DtoAnnouncementIU request, User currentUser);

	RootEntity<DtoAnnouncement> update(Long id, DtoAnnouncementIU request);

	RootEntity<Void> delete(Long id);
}
