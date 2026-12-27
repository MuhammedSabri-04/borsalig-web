// P-13.9 – AI ajanı yazdı: MarketServiceImpl#save içinde fark edilmeyen 3 bozmayı yakalar
package com.muhammedsabri.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.service.impl.MarketServiceImpl;

@ExtendWith(MockitoExtension.class)
class MarketServiceImplSaveTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	@Mock
	private MarketRepository marketRepository;

	private MarketServiceImpl marketService;

	@Captor
	private ArgumentCaptor<Market> marketCaptor;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(LocalDateTime.of(2026, 12, 21, 12, 0).atZone(ISTANBUL).toInstant(), ISTANBUL);
		marketService = new MarketServiceImpl(marketRepository, clock);
	}

	@Test
	@DisplayName("FR-MKT-06 piyasa kaydedilirken ad, para birimi ve hafta sonu açık bilgisi doğru set edilir")
	void marketSaveFields() {
		DtoMarketIU request = new DtoMarketIU(
				"BIST",
				"Borsa Istanbul",
				"TRY",
				LocalTime.of(10, 0),
				LocalTime.of(18, 0),
				new BigDecimal("0.0010"),
				true,
				true
		);

		marketService.create(request);

		verify(marketRepository).saveAndFlush(marketCaptor.capture());
		Market saved = marketCaptor.getValue();

		assertThat(saved.getName()).isEqualTo("Borsa Istanbul");
		assertThat(saved.getCurrency()).isEqualTo("TRY");
		assertThat(saved.isWeekendOpen()).isTrue();
	}
}
