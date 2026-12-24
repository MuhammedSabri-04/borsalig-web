// P-10.5 – Özet raporun hesapları (beklenen değerler elle hesaplanmıştır)
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.dto.DtoInstrumentTradeCount;
import com.muhammedsabri.dto.DtoMarketVolume;
import com.muhammedsabri.dto.DtoReport;
import com.muhammedsabri.dto.DtoTradeSummary;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.impl.ReportServiceImpl;

class ReportServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 14, 30);

	private final TradeRepository tradeRepository = mock(TradeRepository.class);
	private final UserRepository userRepository = mock(UserRepository.class);
	private final LeagueRepository leagueRepository = mock(LeagueRepository.class);
	private final ReportServiceImpl service = new ReportServiceImpl(tradeRepository, userRepository, leagueRepository,
			Clock.fixed(NOW.atZone(ISTANBUL).toInstant(), ISTANBUL));

	// THYAO: 10 × 100 + 5 × 110 = 1.550. BTC: 1 × 2.000.
	@Test
	@DisplayName("FR-RPT-01 / FR-RPT-02 gereksinimdeki örnek: 3 işlem, 3.550,00 hacim, varlık ve piyasa dağılımı")
	void ornek() {
		when(userRepository.countByActiveTrue()).thenReturn(7L);
		when(leagueRepository.countActive(NOW)).thenReturn(2L);
		trades(trade("BTC", "CRYPTO", 1, "2000.0000"), trade("THYAO", "BIST", 2, "1550.0000"));

		assertThat(service.get()).isEqualTo(new DtoReport(7, 2, 3, new BigDecimal("3550.00"),
				List.of(new DtoInstrumentTradeCount("THYAO", 2), new DtoInstrumentTradeCount("BTC", 1)),
				List.of(volume("BIST", "1550.00"), volume("CRYPTO", "2000.00"))));
	}

	@Test
	@DisplayName("FR-RPT-02 en çok işlem gören ilk 5 varlık, eşitlikte sembol alfabetik: A, B, D, C, E")
	void ilkBes() {
		trades(trade("D", "BIST", 2, "1"), trade("A", "BIST", 3, "1"), trade("F", "BIST", 1, "1"),
				trade("B", "BIST", 2, "1"), trade("C", "BIST", 1, "1"), trade("E", "BIST", 1, "1"));

		assertThat(service.get().topInstruments()).extracting(DtoInstrumentTradeCount::symbol)
				.containsExactly("A", "B", "D", "C", "E");
		assertThat(service.get().todayTradeCount()).isEqualTo(10);
	}

	// Kesin toplam 30,0080 → 30,01 olurdu, ekrandaki 10,00 + 20,00 ise 30,00 eder.
	@Test
	@DisplayName("FR-RPT-02 / NFR-API-07 toplam hacim, piyasaların yuvarlanmış hacimlerinin toplamıdır")
	void toplamDagilimaEsit() {
		trades(trade("THYAO", "BIST", 1, "10.0040"), trade("BTC", "CRYPTO", 1, "20.0040"));

		DtoReport report = service.get();

		assertThat(report.volumeByMarket()).containsExactly(volume("BIST", "10.00"), volume("CRYPTO", "20.00"));
		assertThat(report.todayVolume()).isEqualTo("30.00");
	}

	// Ayrı ayrı yuvarlansaydı 1,00 + 1,00 = 2,00 olurdu.
	@Test
	@DisplayName("FR-RPT-02 / NFR-API-07 aynı piyasanın varlıkları önce toplanır, sonra yuvarlanır: 1,0040 + 1,0040 → 2,01")
	void piyasaIciToplam() {
		trades(trade("THYAO", "BIST", 1, "1.0040"), trade("ASELS", "BIST", 1, "1.0040"));

		assertThat(service.get().volumeByMarket()).containsExactly(volume("BIST", "2.01"));
	}

	// Sorgu tam bu aralıkla çağrılmazsa mock boş liste döner ve test düşer.
	@Test
	@DisplayName("FR-RPT-02 bugün, 21 Ara 00:00'dan (dahil) 22 Ara 00:00'a (hariç) kadardır")
	void gunAraligi() {
		when(tradeRepository.summarize(LocalDateTime.of(2026, 12, 21, 0, 0), LocalDateTime.of(2026, 12, 22, 0, 0)))
				.thenReturn(List.of(trade("THYAO", "BIST", 4, "400")));

		assertThat(service.get().todayTradeCount()).isEqualTo(4);
	}

	@Test
	@DisplayName("FR-RPT-02 işlem yoksa sayı 0, hacim 0,00 ve listeler boştur")
	void islemYok() {
		assertThat(service.get()).isEqualTo(new DtoReport(0, 0, 0, new BigDecimal("0.00"), List.of(), List.of()));
	}

	private void trades(DtoTradeSummary... trades) {
		when(tradeRepository.summarize(NOW.toLocalDate().atStartOfDay(), NOW.toLocalDate().plusDays(1).atStartOfDay()))
				.thenReturn(List.of(trades));
	}

	private static DtoTradeSummary trade(String symbol, String marketCode, long count, String volume) {
		return new DtoTradeSummary(symbol, marketCode, count, new BigDecimal(volume));
	}

	private static DtoMarketVolume volume(String marketCode, String volume) {
		return new DtoMarketVolume(marketCode, new BigDecimal(volume));
	}
}
