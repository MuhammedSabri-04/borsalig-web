// P-10.4 – Özet rapor: sayılar, bugünkü işlemler ve hacim
package com.muhammedsabri.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoInstrumentTradeCount;
import com.muhammedsabri.dto.DtoMarketVolume;
import com.muhammedsabri.dto.DtoReport;
import com.muhammedsabri.dto.DtoTradeSummary;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IReportService;

import lombok.RequiredArgsConstructor;

// Bugünün işlemleri tek sorguyla okunur ve dört alan bu listeden hesaplanır: ayrı sorgular olsaydı aralarına yeni bir
// işlem girer, toplam ile dağılım birbirini tutmazdı.
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements IReportService {

	private static final int TOP_LIMIT = 5;
	private static final BigDecimal ZERO = new BigDecimal("0.00");

	private final TradeRepository tradeRepository;
	private final UserRepository userRepository;
	private final LeagueRepository leagueRepository;
	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public DtoReport get() {
		LocalDateTime now = LocalDateTime.now(clock);
		// Clock İstanbul saatindedir, gün de öyle: 00:00:00'daki işlem yeni güne yazılır (FR-RPT-02).
		LocalDate today = now.toLocalDate();
		List<DtoTradeSummary> trades = tradeRepository.summarize(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
		List<DtoMarketVolume> volumeByMarket = volumeByMarket(trades);

		return new DtoReport(userRepository.countByActiveTrue(), leagueRepository.countActive(now),
				trades.stream().mapToLong(DtoTradeSummary::tradeCount).sum(),
				// Yuvarlanmış değerler toplanır: grafikteki dilimlerin toplamı yazan toplama kuruşu kuruşuna eşit olsun.
				volumeByMarket.stream().map(DtoMarketVolume::volume).reduce(ZERO, BigDecimal::add),
				topInstruments(trades), volumeByMarket);
	}

	// Sayı eşitse sembol sırası, sonuç her istekte aynı olsun.
	private static List<DtoInstrumentTradeCount> topInstruments(List<DtoTradeSummary> trades) {
		return trades.stream()
				.sorted(Comparator.comparingLong(DtoTradeSummary::tradeCount).reversed()
						.thenComparing(DtoTradeSummary::symbol))
				.limit(TOP_LIMIT)
				.map(trade -> new DtoInstrumentTradeCount(trade.symbol(), trade.tradeCount()))
				.toList();
	}

	// TreeMap piyasa kodlarını alfabetik tutar. Bugün işlemi olmayan piyasa listede yer almaz.
	private static List<DtoMarketVolume> volumeByMarket(List<DtoTradeSummary> trades) {
		Map<String, BigDecimal> volumes = trades.stream().collect(Collectors.toMap(DtoTradeSummary::marketCode,
				DtoTradeSummary::volume, BigDecimal::add, TreeMap::new));
		return volumes.entrySet().stream()
				.map(entry -> new DtoMarketVolume(entry.getKey(), entry.getValue().setScale(2, RoundingMode.HALF_UP)))
				.toList();
	}
}
