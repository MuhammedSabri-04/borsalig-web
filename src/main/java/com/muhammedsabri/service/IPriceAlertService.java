// P-9.3 – Fiyat alarmı servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;

public interface IPriceAlertService {

	DtoAlert create(Long userId, DtoAlertIU request);

	DtoPage<DtoAlert> list(Long userId, DtoPageIU page);

	void delete(Long userId, Long alertId);
}
