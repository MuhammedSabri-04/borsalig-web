// P-13.9 – AI ajanı yazdı: MarketServiceImpl#save içinde fark edilmeyen 7 bozmayı yakalar
package com.muhammedsabri.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoMarket;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.service.impl.MarketServiceImpl;

@ExtendWith(MockitoExtension.class)
class MarketServiceImplSaveTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	@Mock
	private MarketRepository marketRepository;

	@Test
	@DisplayName("FR-MKT-06 piyasa oluşturulurken istekteki alanlar market nesnesine set edilir ve DTO döner")
	void piyasaOlusturmaAlanlariAktarilir() {
		MarketServiceImpl service = new MarketServiceImpl(marketRepository,
				Clock.fixed(LocalDateTime.of(2026, 12, 21, 12, 0).atZone(ISTANBUL).toInstant(), ISTANBUL));

		DtoMarketIU request = new DtoMarketIU("BIST", "Borsa Istanbul", "TRY", LocalTime.of(10, 0), LocalTime.of(18, 0),
				new BigDecimal("0.0010"), false, true);

		when(marketRepository.saveAndFlush(any(Market.class))).thenAnswer(invocation -> invocation.getArgument(0));

		DtoMarket result = service.create(request);

		assertThat(result).isNotNull();
		assertThat(result.code()).isEqualTo("BIST");
		assertThat(result.name()).isEqualTo("Borsa Istanbul");
		assertThat(result.currency()).isEqualTo("TRY");
		assertThat(result.openTime()).isEqualTo(LocalTime.of(10, 0));
		assertThat(result.closeTime()).isEqualTo(LocalTime.of(18, 0));
		assertThat(result.commissionRate()).isEqualByComparingTo(new BigDecimal("0.0010"));
		assertThat(result.weekendOpen()).isFalse();
		assertThat(result.active()).isTrue();
	}
}
