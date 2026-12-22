// P-6.7 – Varlık ekleme, fiyat geçmişinin sırası ve pasif varlık kuralı
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;

import com.muhammedsabri.dto.DtoInstrument;
import com.muhammedsabri.dto.DtoInstrumentCreateIU;
import com.muhammedsabri.dto.DtoInstrumentFilterIU;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPrice;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.PriceHistory;
import com.muhammedsabri.model.Sector;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PriceHistoryRepository;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.impl.InstrumentServiceImpl;

@ExtendWith(MockitoExtension.class)
class InstrumentServiceImplTest {

	private static final DtoInstrumentCreateIU SISE = new DtoInstrumentCreateIU(1L, 2L, "sise", " Şişecam ",
			new BigDecimal("48.5000"));

	private final Locale defaultLocale = Locale.getDefault();

	@Mock
	private InstrumentRepository instrumentRepository;
	@Mock
	private PriceHistoryRepository priceHistoryRepository;
	@Mock
	private MarketRepository marketRepository;
	@Mock
	private SectorRepository sectorRepository;
	@Mock
	private IPriceService priceService;
	@InjectMocks
	private InstrumentServiceImpl service;

	@AfterEach
	void restoreLocale() {
		Locale.setDefault(defaultLocale);
	}

	// Türkçe Windows'ta varsayılan locale tr-TR'dir: "sise".toUpperCase() orada "SİSE" verir.
	@Test
	@DisplayName("FR-MKT-10 sembol Türkçe bilgisayarda da SISE olarak saklanır, ilk fiyat kaydı yazılır")
	void sembolBuyutulur() {
		Locale.setDefault(Locale.of("tr", "TR"));
		when(marketRepository.findById(1L)).thenReturn(Optional.of(new Market()));
		when(sectorRepository.findById(2L)).thenReturn(Optional.of(new Sector()));

		DtoInstrument eklenen = service.create(SISE);

		ArgumentCaptor<Instrument> kaydedilen = ArgumentCaptor.forClass(Instrument.class);
		verify(instrumentRepository).saveAndFlush(kaydedilen.capture());
		assertThat(kaydedilen.getValue().getSymbol()).isEqualTo("SISE");
		assertThat(kaydedilen.getValue().getName()).isEqualTo("Şişecam");
		assertThat(kaydedilen.getValue().getCurrentPrice()).isEqualByComparingTo("48.5000");
		assertThat(eklenen.symbol()).isEqualTo("SISE");
		verify(priceService).recordPrice(kaydedilen.getValue());
	}

	@Test
	@DisplayName("FR-MKT-10 kayıtlı sembol CONFLICT alır: önceden kayıtlıysa da, aynı anda eklenmişse de")
	void kayitliSembol() {
		when(instrumentRepository.existsBySymbol("SISE")).thenReturn(true);
		assertError(() -> service.create(SISE), MessageType.CONFLICT);
		verify(instrumentRepository, never()).saveAndFlush(any());

		// Aynı sembolle aynı anda gelen iki istek existsBySymbol'ü birlikte geçebilir, ikincisini unique kısıtı durdurur.
		when(instrumentRepository.existsBySymbol("SISE")).thenReturn(false);
		when(marketRepository.findById(1L)).thenReturn(Optional.of(new Market()));
		when(sectorRepository.findById(2L)).thenReturn(Optional.of(new Sector()));
		when(instrumentRepository.saveAndFlush(any()))
				.thenThrow(new DataIntegrityViolationException("uk_instruments_symbol"));
		assertError(() -> service.create(SISE), MessageType.CONFLICT);

		verifyNoInteractions(priceService);
	}

	@Test
	@DisplayName("FR-MKT-10 olmayan piyasa veya sektör NO_RECORD_EXIST alır, varlık kaydedilmez")
	void olmayanPiyasaVeSektor() {
		assertError(() -> service.create(SISE), MessageType.NO_RECORD_EXIST);

		when(marketRepository.findById(1L)).thenReturn(Optional.of(new Market()));
		assertError(() -> service.create(SISE), MessageType.NO_RECORD_EXIST);

		verify(instrumentRepository, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("FR-MKT-05 veritabanından yeniden eskiye gelen kayıtlar eskiden yeniye döner")
	void fiyatGecmisiSirasi() {
		when(instrumentRepository.existsById(5L)).thenReturn(true);
		when(priceHistoryRepository.findByInstrumentIdOrderByRecordedAtDescIdDesc(5L, Limit.of(3)))
				.thenReturn(List.of(history("103", 3), history("102", 2), history("101", 1)));

		assertThat(service.prices(5L, 3)).extracting(DtoPrice::price)
				.containsExactly(new BigDecimal("101"), new BigDecimal("102"), new BigDecimal("103"));
	}

	@ParameterizedTest(name = "parametre {0}, yetki {1} → {2}")
	@CsvSource({ "true, true, true", "true, false, false", "false, true, false" })
	@DisplayName("FR-MKT-03 pasif varlık ancak hem istenir hem yetki varsa aranır, yetkisi olmayanda parametre yok sayılır")
	void pasifVarlikKurali(boolean parametre, boolean yetki, boolean beklenen) {
		when(instrumentRepository.search(any(), any(), any(), anyBoolean(), any())).thenReturn(Page.empty());

		service.search(new DtoInstrumentFilterIU("BIST", 4L, "thy", parametre), new DtoPageIU(null, null), yetki);

		verify(instrumentRepository).search(eq("BIST"), eq(4L), eq("thy"), eq(beklenen), any());
	}

	private static PriceHistory history(String price, int minute) {
		PriceHistory history = new PriceHistory();
		history.setPrice(new BigDecimal(price));
		history.setRecordedAt(LocalDateTime.of(2026, 12, 21, 10, minute));
		return history;
	}

	private static void assertError(ThrowingCallable call, MessageType expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(expected));
	}
}
