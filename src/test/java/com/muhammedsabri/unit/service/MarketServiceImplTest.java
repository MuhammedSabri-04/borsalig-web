// P-6.7 – Piyasa saatleri ve piyasa kuralları
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.service.impl.MarketServiceImpl;

// 21 Aralık 2026 pazartesi, 25 Aralık cuma, 26 Aralık cumartesi, 27 Aralık pazar, 28 Aralık pazartesi.
@ExtendWith(MockitoExtension.class)
class MarketServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	@Mock
	private MarketRepository marketRepository;

	@ParameterizedTest(name = "{0} → açık: {1}")
	@CsvSource({ "2026-12-21T09:59:59, false", "2026-12-21T10:00:00, true", "2026-12-21T17:59:59, true",
			"2026-12-21T18:00:00, false", "2026-12-26T12:00:00, false", "2026-12-27T12:00:00, false" })
	@DisplayName("FR-SIM-01 BIST 10:00 dahil 18:00 hariç açıktır, hafta sonu gün boyu kapalıdır")
	void bistSaatleri(LocalDateTime an, boolean acik) {
		Market bist = market("10:00", "18:00", false);

		assertThat(serviceAt(an).isOpen(bist)).isEqualTo(acik);
	}

	@ParameterizedTest(name = "{0} → açık: {1}")
	@CsvSource({ "2026-12-21T00:00:00, true", "2026-12-21T03:00:00, true", "2026-12-26T12:00:00, true",
			"2026-12-27T23:59:59, true" })
	@DisplayName("FR-SIM-01 açılış ve kapanışı aynı olan, hafta sonu da çalışan piyasa (CRYPTO) hep açıktır")
	void kriptoSaatleri(LocalDateTime an, boolean acik) {
		Market crypto = market("00:00", "00:00", true);

		assertThat(serviceAt(an).isOpen(crypto)).isEqualTo(acik);
	}

	@ParameterizedTest(name = "{0} → açık: {1}")
	@CsvSource({ "2026-12-25T23:59:59, true", "2026-12-26T00:00:00, false", "2026-12-27T23:59:59, false",
			"2026-12-28T00:00:00, true" })
	@DisplayName("FR-SIM-01 gün boyu açık ama hafta sonu kapalı piyasa (FX) cumartesi 00:00'da kapanır, pazartesi 00:00'da açılır")
	void dovizSaatleri(LocalDateTime an, boolean acik) {
		Market fx = market("00:00", "00:00", false);

		assertThat(serviceAt(an).isOpen(fx)).isEqualTo(acik);
	}

	@Test
	@DisplayName("FR-SIM-01 pasif piyasa saat aralığında olsa da kapalıdır")
	void pasifPiyasaKapali() {
		Market pasif = market("10:00", "18:00", true);
		pasif.setActive(false);

		assertThat(serviceAt(LocalDateTime.of(2026, 12, 21, 12, 0)).isOpen(pasif)).isFalse();
	}

	@Test
	@DisplayName("FR-SIM-01 kapanışı açılıştan önce olan piyasa closeTime hatası alır, kaydedilmez")
	void kapanisAcilistanOnce() {
		assertThatThrownBy(() -> service().create(request("GECE", "22:00", "02:00")))
				.isInstanceOfSatisfying(FieldValidationException.class,
						e -> assertThat(e.getField()).isEqualTo("closeTime"));
		assertThatThrownBy(() -> service().update(7L, request("GECE", "22:00", "02:00")))
				.isInstanceOf(FieldValidationException.class);

		verify(marketRepository, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("FR-MKT-06 kayıtlı kod CONFLICT alır, hiçbir şey kaydedilmez")
	void kayitliKod() {
		when(marketRepository.existsByCode("BIST")).thenReturn(true);

		assertError(() -> service().create(request("BIST", "10:00", "18:00")), MessageType.CONFLICT);

		verify(marketRepository, never()).saveAndFlush(any());
	}

	// Aynı kodla aynı anda gelen iki istek existsByCode'u birlikte geçebilir, ikincisini unique kısıtı durdurur.
	@Test
	@DisplayName("FR-MKT-06 veritabanının unique ihlali de CONFLICT olur")
	void uniqueIhlali() {
		when(marketRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_markets_code"));

		assertError(() -> service().create(request("BIST", "10:00", "18:00")), MessageType.CONFLICT);
	}

	@Test
	@DisplayName("FR-MKT-08 veritabanının silmeyi engellediği piyasa BUSINESS_RULE alır")
	void bagliKaydiOlanPiyasaSilinemez() {
		when(marketRepository.findById(7L)).thenReturn(Optional.of(market("10:00", "18:00", false)));
		doThrow(new DataIntegrityViolationException("fk_instruments_market")).when(marketRepository).flush();

		assertError(() -> service().delete(7L), MessageType.BUSINESS_RULE);
	}

	private MarketServiceImpl service() {
		return serviceAt(LocalDateTime.of(2026, 12, 21, 12, 0));
	}

	private MarketServiceImpl serviceAt(LocalDateTime istanbulTime) {
		return new MarketServiceImpl(marketRepository, Clock.fixed(istanbulTime.atZone(ISTANBUL).toInstant(), ISTANBUL));
	}

	private static Market market(String open, String close, boolean weekendOpen) {
		Market market = new Market();
		market.setOpenTime(LocalTime.parse(open));
		market.setCloseTime(LocalTime.parse(close));
		market.setWeekendOpen(weekendOpen);
		return market;
	}

	private static DtoMarketIU request(String code, String open, String close) {
		return new DtoMarketIU(code, "Deneme", "TRY", LocalTime.parse(open), LocalTime.parse(close),
				new BigDecimal("0.0020"), false, true);
	}

	private static void assertError(ThrowingCallable call, MessageType expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(expected));
	}
}
