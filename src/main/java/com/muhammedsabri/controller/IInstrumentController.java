// P-6.4 – Varlık adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoInstrument;
import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentFilterIU;
import com.muhammedsabri.dto.DtoInstrumentUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPrice;
import com.muhammedsabri.dto.DtoPriceQueryIU;
import com.muhammedsabri.model.User;

public interface IInstrumentController {

	RootEntity<DtoPage<DtoInstrument>> search(DtoInstrumentFilterIU filter, DtoPageIU page, User currentUser);

	RootEntity<DtoInstrument> get(Long id);

	RootEntity<List<DtoPrice>> prices(Long id, DtoPriceQueryIU query);

	RootEntity<DtoInstrument> create(DtoInstrumentCreateIU request);

	RootEntity<DtoInstrument> update(Long id, DtoInstrumentUpdateIU request);

	RootEntity<Void> delete(Long id);
}
