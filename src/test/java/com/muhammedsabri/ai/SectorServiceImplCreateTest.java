// P-13.9 – AI ajanı yazdı: SectorServiceImpl#create içinde fark edilmeyen 1 bozmayı yakalar
package com.muhammedsabri.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoSector;
import com.muhammedsabri.dto.DtoSectorIU;
import com.muhammedsabri.model.Sector;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.impl.SectorServiceImpl;

@ExtendWith(MockitoExtension.class)
class SectorServiceImplCreateTest {

	@Mock
	private SectorRepository sectorRepository;

	@InjectMocks
	private SectorServiceImpl sectorService;

	@Test
	@DisplayName("FR-MKT-09 sektör başarılı şekilde oluşturulur ve kaydedilen nesne dönülür")
	void createSectorSuccess() {
		DtoSectorIU request = new DtoSectorIU(" Teknoloji ");
		when(sectorRepository.existsByName("Teknoloji")).thenReturn(false);

		DtoSector result = sectorService.create(request);

		ArgumentCaptor<Sector> captor = ArgumentCaptor.forClass(Sector.class);
		verify(sectorRepository).saveAndFlush(captor.capture());
		assertThat(captor.getValue().getName()).isEqualTo("Teknoloji");
		assertThat(result).isNotNull();
		assertThat(result.name()).isEqualTo("Teknoloji");
	}
}
