// P-6.7 – Simülatör adımı, dakikalık kayıt ve piyasa olayı, P-9.5 – alarm denetimi
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoMarketEvent;
import com.muhammedsabri.dto.DtoMarketEventIU;
import com.muhammedsabri.dto.MarketEventTarget;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.PriceHistory;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PriceHistoryRepository;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.IPriceAlertService;
import com.muhammedsabri.service.PriceGenerator;
import com.muhammedsabri.service.impl.PriceServiceImpl;

@ExtendWith(MockitoExtension.class)
class PriceServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0, 7);

	@Mock
	private InstrumentRepository instrumentRepository;
	@Mock
	private PriceHistoryRepository priceHistoryRepository;
	@Mock
	private MarketRepository marketRepository;
	@Mock
	private SectorRepository sectorRepository;
	@Mock
	private IMarketService marketService;
	@Mock
	private IPriceAlertService priceAlertService;
	@Captor
	private ArgumentCaptor<List<PriceHistory>> history;

	private PriceServiceImpl service;

	// Rastgele değer hep en uçta: her adım tam +%2. Saatin 987 milisaniyesi, kaydın saniyeye yuvarlandığını gösterir.
	@BeforeEach
	void setUp() {
		Random plusTwoPercent = new Random() {
			@Override
			public double nextGaussian() {
				return 100;
			}
		};
		Clock clock = Clock.fixed(NOW.plusNanos(987_000_000).atZone(ISTANBUL).toInstant(), ISTANBUL);
		service = new PriceServiceImpl(instrumentRepository, priceHistoryRepository, marketRepository, sectorRepository,
				marketService, priceAlertService, new PriceGenerator(plusTwoPercent), clock);
	}

	@Test
	@DisplayName("FR-SIM-05 adım açık piyasadaki fiyatı değiştirir, kapalı piyasadakine dokunmaz, geçmişe yazmaz")
	void adimSadeceAcikPiyasada() {
		Instrument acik = instrument("100.0000");
		Instrument kapali = instrument("100.0000");
		when(instrumentRepository.lockActive(null, null)).thenReturn(List.of(acik, kapali));
		when(marketService.isOpen(acik.getMarket())).thenReturn(true);
		when(marketService.isOpen(kapali.getMarket())).thenReturn(false);

		service.simulateStep();

		assertThat(acik.getCurrentPrice()).isEqualByComparingTo("102.0000");
		assertThat(kapali.getCurrentPrice()).isEqualByComparingTo("100.0000");
		verifyNoInteractions(priceHistoryRepository);
		verify(priceAlertService).checkAlerts(List.of(acik));
	}

	@Test
	@DisplayName("NFR-TST-01 / FR-ALR-02 testin verdiği fiyat yazılır, geçmişe girer ve alarmlar denetlenir")
	void testFiyati() {
		Instrument varlik = instrument("100.0000");
		when(instrumentRepository.findBySymbol("THYAO")).thenReturn(Optional.of(varlik));

		service.setPrice("THYAO", new BigDecimal("110.0000"));

		assertThat(varlik.getCurrentPrice()).isEqualByComparingTo("110.0000");
		assertHistory(varlik);
		verify(priceAlertService).checkAlerts(List.of(varlik));
	}

	@Test
	@DisplayName("FR-SIM-06 dakikalık kayıt her aktif varlığa o anki fiyatla bir satır yazar, zaman saniyeye yuvarlanır")
	void dakikalikKayit() {
		Instrument birinci = instrument("310.0000");
		Instrument ikinci = instrument("43.5000");
		when(instrumentRepository.findByActiveTrueOrderById()).thenReturn(List.of(birinci, ikinci));

		service.recordHistory();

		assertHistory(birinci, ikinci);
		// Piyasa açık mı diye sorulmaz: kapalı piyasadaki varlığa da kayıt yazılır. Fiyat değişmediği için alarm denetlenmez.
		verifyNoInteractions(marketService, priceAlertService);
	}

	// 33,3333 × 1,05 = 34,999965 → 35,0000. 0,0001 × 0,50 = 0,00005 → 0,0001.
	@ParameterizedTest(name = "{0} %{1} → {2}")
	@CsvSource({ "100.0000, -5, 95.0000", "33.3333, 5, 35.0000", "0.0001, -50, 0.0001" })
	@DisplayName("FR-SIM-08 piyasa olayı fiyatı yüzdeyle değiştirir ve geçmişe yazar, piyasanın açık olup olmadığına bakmaz")
	void piyasaOlayi(BigDecimal eski, BigDecimal yuzde, BigDecimal beklenen) {
		Instrument varlik = instrument(eski.toPlainString());
		when(sectorRepository.existsById(3L)).thenReturn(true);
		when(instrumentRepository.lockActive(null, 3L)).thenReturn(List.of(varlik));

		DtoMarketEvent sonuc = service.applyMarketEvent(new DtoMarketEventIU(MarketEventTarget.SECTOR, 3L, yuzde));

		assertThat(varlik.getCurrentPrice()).isEqualByComparingTo(beklenen);
		assertThat(sonuc.affectedInstruments()).isEqualTo(1);
		assertHistory(varlik);
		verifyNoInteractions(marketService);
	}

	@Test
	@DisplayName("FR-SIM-08 hedef piyasa ise o piyasanın bütün aktif varlıkları değişir, sayıları cevapta döner")
	void piyasaHedefi() {
		Instrument birinci = instrument("100.0000");
		Instrument ikinci = instrument("200.0000");
		when(marketRepository.existsById(7L)).thenReturn(true);
		when(instrumentRepository.lockActive(7L, null)).thenReturn(List.of(birinci, ikinci));

		DtoMarketEvent sonuc = service.applyMarketEvent(event(MarketEventTarget.MARKET, 7L, "10"));

		assertThat(birinci.getCurrentPrice()).isEqualByComparingTo("110.0000");
		assertThat(ikinci.getCurrentPrice()).isEqualByComparingTo("220.0000");
		assertThat(sonuc.affectedInstruments()).isEqualTo(2);
		assertHistory(birinci, ikinci);
		verify(priceAlertService).checkAlerts(List.of(birinci, ikinci));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "0.00" })
	@DisplayName("FR-SIM-08 yüzde 0 olan olay percent hatası alır, hiçbir varlık okunmaz")
	void yuzdeSifir(String yuzde) {
		assertThatThrownBy(() -> service.applyMarketEvent(event(MarketEventTarget.SECTOR, 3L, yuzde)))
				.isInstanceOfSatisfying(FieldValidationException.class,
						e -> assertThat(e.getField()).isEqualTo("percent"));

		verifyNoInteractions(instrumentRepository, priceHistoryRepository);
	}

	@ParameterizedTest
	@EnumSource(MarketEventTarget.class)
	@DisplayName("FR-SIM-08 olmayan piyasa veya sektör NO_RECORD_EXIST alır")
	void olmayanHedef(MarketEventTarget hedef) {
		assertThatThrownBy(() -> service.applyMarketEvent(event(hedef, 999L, "-5")))
				.isInstanceOfSatisfying(BaseException.class,
						e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));

		verifyNoInteractions(instrumentRepository, priceHistoryRepository);
	}

	// Her varlığa o anki fiyatıyla ve NOW zamanıyla tek kayıt.
	private void assertHistory(Instrument... instruments) {
		verify(priceHistoryRepository).saveAll(history.capture());
		assertThat(history.getValue()).extracting(PriceHistory::getInstrument).containsExactly(instruments);
		assertThat(history.getValue()).allSatisfy(kayit -> {
			assertThat(kayit.getPrice()).isEqualByComparingTo(kayit.getInstrument().getCurrentPrice());
			assertThat(kayit.getRecordedAt()).isEqualTo(NOW);
		});
	}

	private static DtoMarketEventIU event(MarketEventTarget target, Long id, String percent) {
		return new DtoMarketEventIU(target, id, new BigDecimal(percent));
	}

	// Her varlık kendi piyasasındadır: isOpen cevabı varlığa göre ayrılabilsin.
	private static Instrument instrument(String price) {
		Instrument instrument = new Instrument();
		instrument.setMarket(new Market());
		instrument.setCurrentPrice(new BigDecimal(price));
		return instrument;
	}
}
