// P-9.5 – Fiyat alarmı kuralları: kurma, silme ve tetikleme
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.AlertCondition;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.PriceAlert;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.PriceAlertRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.impl.PriceAlertServiceImpl;

@ExtendWith(MockitoExtension.class)
class PriceAlertServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0, 7);
	private static final Long ALI = 1L;
	private static final Long VELI = 2L;
	private static final Long THYAO = 10L;

	@Mock
	private PriceAlertRepository priceAlertRepository;
	@Mock
	private InstrumentRepository instrumentRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private INotificationService notificationService;

	private PriceAlertServiceImpl service;
	private final Instrument thyao = instrument();

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.plusNanos(987_000_000).atZone(ISTANBUL).toInstant(), ISTANBUL);
		service = new PriceAlertServiceImpl(priceAlertRepository, instrumentRepository, userRepository,
				notificationService, clock);
	}

	// Fiyat 120 iken ABOVE 110: koşul zaten sağlanıyor.
	@Test
	@DisplayName("FR-ALR-01 / FR-ALR-05 alarm, koşulu o anda sağlansa da aktif kurulur; zaman saniyeye yuvarlanır")
	void kurma() {
		User ali = user(ALI);
		when(instrumentRepository.findById(THYAO)).thenReturn(Optional.of(thyao));
		when(userRepository.getReferenceById(ALI)).thenReturn(ali);

		DtoAlert created = service.create(ALI, request("110.0000"));

		ArgumentCaptor<PriceAlert> saved = ArgumentCaptor.forClass(PriceAlert.class);
		verify(priceAlertRepository).save(saved.capture());
		assertThat(saved.getValue().getUser()).isSameAs(ali);
		assertThat(created).isEqualTo(new DtoAlert(null, THYAO, "THYAO", "Türk Hava Yolları", AlertCondition.ABOVE,
				new BigDecimal("110.0000"), true, NOW, null));
		verifyNoInteractions(notificationService);
	}

	@Test
	@DisplayName("FR-ALR-01 / S15 pasif varlığa ve pasif piyasadaki varlığa alarm BUSINESS_RULE, kayıt yapılmaz")
	void pasifVarlik() {
		when(instrumentRepository.findById(THYAO)).thenReturn(Optional.of(thyao));

		thyao.setActive(false);
		assertError(() -> service.create(ALI, request("110")), MessageType.BUSINESS_RULE);
		thyao.setActive(true);
		thyao.getMarket().setActive(false);
		assertError(() -> service.create(ALI, request("110")), MessageType.BUSINESS_RULE);

		verify(priceAlertRepository, never()).save(any());
	}

	@Test
	@DisplayName("FR-ALR-01 olmayan varlığa alarm NO_RECORD_EXIST")
	void olmayanVarlik() {
		assertError(() -> service.create(ALI, request("110")), MessageType.NO_RECORD_EXIST);
	}

	@Test
	@DisplayName("FR-ALR-07 / FR-ALR-08 / INV-07 sahibi siler; başkası FORBIDDEN, olmayan alarm NO_RECORD_EXIST")
	void silme() {
		PriceAlert alert = new PriceAlert();
		alert.setUser(user(ALI));
		when(priceAlertRepository.findById(5L)).thenReturn(Optional.of(alert));

		assertError(() -> service.delete(VELI, 5L), MessageType.FORBIDDEN);
		assertError(() -> service.delete(ALI, 99L), MessageType.NO_RECORD_EXIST);
		verify(priceAlertRepository, never()).delete(any());

		service.delete(ALI, 5L);
		verify(priceAlertRepository).delete(alert);
	}

	@Test
	@DisplayName("FR-ALR-03 tetiklenen alarm pasifleşir, triggeredAt dolar ve sahibine hedefle güncel fiyatı yazan tek bildirim gider")
	void tetikleme() {
		User ali = user(ALI);
		PriceAlert alert = new PriceAlert();
		alert.setUser(ali);
		alert.setInstrument(thyao);
		alert.setTargetPrice(new BigDecimal("110.0000"));
		thyao.setCurrentPrice(new BigDecimal("112.3500"));
		when(priceAlertRepository.lockTriggered(List.of(THYAO))).thenReturn(List.of(alert));

		service.checkAlerts(List.of(thyao));

		assertThat(alert.isActive()).isFalse();
		assertThat(alert.getTriggeredAt()).isEqualTo(NOW);
		verify(notificationService).notify(ali, NotificationType.PRICE_ALERT, "Fiyat alarmı: THYAO",
				"THYAO 110,00 TL hedefinize ulaştı. Şu anki fiyat: 112,35 TL");
		verifyNoMoreInteractions(notificationService);
	}

	@Test
	@DisplayName("FR-ALR-02 fiyatı değişen varlık yoksa alarm sorgusu atılmaz")
	void degisenYok() {
		service.checkAlerts(List.of());

		verifyNoInteractions(priceAlertRepository, notificationService);
	}

	private static void assertError(ThrowingCallable action, MessageType type) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(type));
	}

	private static DtoAlertIU request(String target) {
		return new DtoAlertIU(THYAO, AlertCondition.ABOVE, new BigDecimal(target));
	}

	private static User user(Long id) {
		User user = new User();
		user.setId(id);
		return user;
	}

	private static Instrument instrument() {
		Market market = new Market();
		market.setActive(true);
		Instrument instrument = new Instrument();
		instrument.setId(THYAO);
		instrument.setSymbol("THYAO");
		instrument.setName("Türk Hava Yolları");
		instrument.setMarket(market);
		instrument.setActive(true);
		instrument.setCurrentPrice(new BigDecimal("120.0000"));
		return instrument;
	}
}
