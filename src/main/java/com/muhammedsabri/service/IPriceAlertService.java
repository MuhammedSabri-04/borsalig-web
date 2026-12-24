// P-9.3 – Fiyat alarmı servisi sözleşmesi, P-9.4 – alarmların denetimi
package com.muhammedsabri.service;

import java.util.Collection;

import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.Instrument;

public interface IPriceAlertService {

	DtoAlert create(Long userId, DtoAlertIU request);

	DtoPage<DtoAlert> list(Long userId, DtoPageIU page);

	void delete(Long userId, Long alertId);

	// Fiyatı az önce değişen varlıkların alarmlarını denetler, sadece IPriceService çağırır (FR-ALR-02).
	void checkAlerts(Collection<Instrument> changed);
}
