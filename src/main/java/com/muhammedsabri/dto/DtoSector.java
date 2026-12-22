// P-6.2 – Sektör cevabı (FR-MKT-02)
package com.muhammedsabri.dto;

import com.muhammedsabri.model.Sector;

public record DtoSector(Long id, String name) {

	public static DtoSector from(Sector sector) {
		return new DtoSector(sector.getId(), sector.getName());
	}
}
