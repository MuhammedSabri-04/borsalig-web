// P-6.4 – Varlık servisi sözleşmesi
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoInstrument;
import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentFilterIU;
import com.muhammedsabri.dto.DtoInstrumentUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPrice;

public interface IInstrumentService {

	// canSeeInactive: kullanıcının pasif varlıkları görme yetkisi var mı. Yoksa filter.includeInactive yok sayılır.
	DtoPage<DtoInstrument> search(DtoInstrumentFilterIU filter, DtoPageIU page, boolean canSeeInactive);

	DtoInstrument get(Long id);

	// Son limit kayıt, grafik için eskiden yeniye.
	List<DtoPrice> prices(Long id, int limit);

	DtoInstrument create(DtoInstrumentCreateIU request);

	DtoInstrument update(Long id, DtoInstrumentUpdateIU request);

	void delete(Long id);
}
