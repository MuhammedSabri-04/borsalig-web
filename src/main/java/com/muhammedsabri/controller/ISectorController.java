// P-6.2 – Sektör adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoSector;
import com.muhammedsabri.dto.DtoSectorIU;

public interface ISectorController {

	RootEntity<List<DtoSector>> list();

	RootEntity<DtoSector> create(DtoSectorIU request);

	RootEntity<DtoSector> update(Long id, DtoSectorIU request);

	RootEntity<Void> delete(Long id);
}
