// P-6.2 – Sektör servisi sözleşmesi
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoSector;
import com.muhammedsabri.dto.DtoSectorIU;

public interface ISectorService {

	List<DtoSector> list();

	DtoSector create(DtoSectorIU request);

	DtoSector update(Long id, DtoSectorIU request);

	void delete(Long id);
}
