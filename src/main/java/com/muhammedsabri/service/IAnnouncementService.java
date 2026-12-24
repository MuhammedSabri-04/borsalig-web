// P-10.1 – Duyuru servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoAnnouncement;
import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;

public interface IAnnouncementService {

	DtoPage<DtoAnnouncement> list(DtoPageIU page);

	DtoAnnouncement create(Long userId, DtoAnnouncementIU request);

	DtoAnnouncement update(Long announcementId, DtoAnnouncementIU request);

	void delete(Long announcementId);
}
