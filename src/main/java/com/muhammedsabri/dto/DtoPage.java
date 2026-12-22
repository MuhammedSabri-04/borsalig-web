// P-6.1 – Sayfalı liste cevabı (NFR-API-04)
package com.muhammedsabri.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

// Sayfalı bütün listeler bu biçimde döner, mobil de bunu okur. Spring'in Page nesnesi cevaba konmaz:
// JSON'unda fazladan alanlar vardır ve sözleşme Spring sürümüne bağlanmış olurdu.
public record DtoPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

	// mapper entity'yi DTO'ya çevirir: DtoPage.from(page, DtoInstrument::from)
	public static <E, D> DtoPage<D> from(Page<E> page, Function<E, D> mapper) {
		return new DtoPage<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}
}
