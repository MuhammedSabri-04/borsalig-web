// P-6.7 – Sayfalı liste cevabı ve sayfa isteği testleri
package com.muhammedsabri.unit.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;

class DtoPageTest {

	// Gereksinimdeki örnek: 45 kayıt, sayfa boyutu 20 → 20 + 20 + 5, yani 3 sayfa ve son sayfada 5 kayıt.
	@Test
	@DisplayName("NFR-API-04 45 kaydın son sayfası 5 kayıt, 3 sayfa ve toplam 45 ile çevrilir")
	void sonSayfa() {
		PageImpl<Integer> page = new PageImpl<>(List.of(41, 42, 43, 44, 45), PageRequest.of(2, 20), 45);

		DtoPage<String> dto = DtoPage.from(page, sayi -> "no " + sayi);

		assertThat(dto.content()).containsExactly("no 41", "no 42", "no 43", "no 44", "no 45");
		assertThat(dto.page()).isEqualTo(2);
		assertThat(dto.size()).isEqualTo(20);
		assertThat(dto.totalElements()).isEqualTo(45);
		assertThat(dto.totalPages()).isEqualTo(3);
	}

	@Test
	@DisplayName("NFR-API-04 sayfa isteği sayfa numarasını, boyutu ve sıralamayı sorguya taşır")
	void sayfaIstegi() {
		Pageable pageable = new DtoPageIU(2, 50).toPageable(Sort.by("symbol"));

		assertThat(pageable.getPageNumber()).isEqualTo(2);
		assertThat(pageable.getPageSize()).isEqualTo(50);
		assertThat(pageable.getSort()).isEqualTo(Sort.by("symbol"));
	}
}
