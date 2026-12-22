// P-6.1 – Sayfa isteği: ?page=&size= (NFR-API-04)
package com.muhammedsabri.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Controller bunu @Valid @ParameterObject ile alır. Kurallar controller metodunun parametresine yazılsaydı
// arayüz + impl yapısında o controller'ın bütün istekleri 500 dönerdi (AGENTS.md "Bilinen tuzaklar").
public record DtoPageIU(
		@Min(value = 0, message = "Sayfa numarası 0'dan küçük olamaz")
		// Üst sınır olmasa çok büyük sayfa numarasında page x size int'e sığmaz ve Spring Data hata fırlatırdı.
		@Max(value = 1_000_000, message = "Sayfa numarası en fazla 1000000 olabilir")
		Integer page,

		@Min(value = 1, message = "Sayfa boyutu en az 1 olabilir")
		@Max(value = 100, message = "Sayfa boyutu en fazla 100 olabilir")
		Integer size) {

	// Parametre gönderilmezse null gelir, varsayılan burada yazılır.
	public DtoPageIU {
		page = page == null ? 0 : page;
		size = size == null ? 20 : size;
	}

	public Pageable toPageable(Sort sort) {
		return PageRequest.of(page, size, sort);
	}
}
