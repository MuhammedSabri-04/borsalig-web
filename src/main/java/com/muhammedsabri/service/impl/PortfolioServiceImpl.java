// P-7.2 – Portföy listesi, değerleme, sahiplik ve işlem geçmişi, P-8.1 – toplam değer
package com.muhammedsabri.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoHolding;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPortfolio;
import com.muhammedsabri.dto.DtoPortfolioSummary;
import com.muhammedsabri.dto.DtoTrade;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Holding;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.repository.HoldingRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.service.IPortfolioService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PortfolioServiceImpl implements IPortfolioService {

	// Aynı saniyede gerçekleşen işlemlerin sırasını id belirler.
	private static final Sort NEWEST_FIRST = Sort.by("executedAt", "id").descending();

	private final PortfolioRepository portfolioRepository;
	private final HoldingRepository holdingRepository;
	private final LeagueMemberRepository leagueMemberRepository;
	private final TradeRepository tradeRepository;
	private final Clock clock;

	@Override
	public Portfolio findOwned(Long portfolioId, Long userId) {
		Portfolio portfolio = portfolioRepository.findById(portfolioId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Portföy bulunamadı")));
		if (!portfolio.getUser().getId().equals(userId)) {
			throw new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null));
		}
		return portfolio;
	}

	// Pozisyonlar ve üyelikler bütün portföyler için birer sorguda okunur, portföy başına sorgu atılmaz.
	// REPEATABLE_READ: bütün sorgular aynı anın kayıtlarını görür. Yoksa nakit okunduktan sonra gerçekleşen bir alım iki
	// kez sayılırdı (eski nakit + yeni pozisyon).
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<DtoPortfolioSummary> list(Long userId, Long leagueId) {
		List<Portfolio> portfolios = portfolioRepository.findByUser(userId, leagueId);
		Map<Long, BigDecimal> totalValues = totalValues(portfolios);
		Map<Long, LeagueMember> memberships = memberships(userId, portfolios);
		LocalDateTime now = LocalDateTime.now(clock);
		return portfolios.stream()
				.map(portfolio -> toSummary(portfolio, totalValues.get(portfolio.getId()), memberships, now))
				.toList();
	}

	// REPEATABLE_READ: list ile aynı neden.
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public DtoPortfolio get(Long userId, Long portfolioId) {
		Portfolio portfolio = findOwned(portfolioId, userId);
		List<Holding> holdings = holdingRepository.findByPortfolioIdInOrderByInstrumentSymbol(List.of(portfolioId));
		BigDecimal holdingsValue = holdingsValue(holdings);
		BigDecimal totalValue = portfolio.getCashBalance().add(holdingsValue);
		return new DtoPortfolio(portfolio.getId(), portfolio.getCashBalance(), portfolio.getReservedCash(),
				portfolio.getCashBalance().subtract(portfolio.getReservedCash()), holdingsValue, totalValue,
				portfolio.getStartingBalance(), totalValue.subtract(portfolio.getStartingBalance()),
				holdings.stream().map(this::toDto).toList());
	}

	@Override
	public DtoPage<DtoTrade> trades(Long userId, Long portfolioId, DtoPageIU page) {
		findOwned(portfolioId, userId);
		return DtoPage.from(tradeRepository.findByOrderPortfolioId(portfolioId, page.toPageable(NEWEST_FIRST)),
				DtoTrade::from);
	}

	@Override
	public Map<Long, BigDecimal> totalValues(Collection<Portfolio> portfolios) {
		Map<Long, List<Holding>> holdings = holdingRepository
				.findByPortfolioIdInOrderByInstrumentSymbol(portfolios.stream().map(Portfolio::getId).toList()).stream()
				.collect(Collectors.groupingBy(holding -> holding.getPortfolio().getId()));
		return portfolios.stream().collect(Collectors.toMap(Portfolio::getId, portfolio -> portfolio.getCashBalance()
				.add(holdingsValue(holdings.getOrDefault(portfolio.getId(), List.of())))));
	}

	private Map<Long, LeagueMember> memberships(Long userId, List<Portfolio> portfolios) {
		List<Long> leagueIds = portfolios.stream().map(Portfolio::getLeague).filter(Objects::nonNull).map(League::getId)
				.toList();
		return leagueMemberRepository.findByUserIdAndLeagueIdIn(userId, leagueIds).stream()
				.collect(Collectors.toMap(member -> member.getLeague().getId(), Function.identity()));
	}

	private DtoPortfolioSummary toSummary(Portfolio portfolio, BigDecimal totalValue,
			Map<Long, LeagueMember> memberships, LocalDateTime now) {
		League league = portfolio.getLeague();
		if (league == null) {
			return new DtoPortfolioSummary(portfolio.getId(), null, null, null, null, portfolio.getCashBalance(),
					totalValue);
		}
		// Üyelik kaydı bulunamazsa bütün liste 500 dönmesin.
		LeagueMember membership = memberships.get(league.getId());
		return new DtoPortfolioSummary(portfolio.getId(), league.getId(), league.getName(), league.statusAt(now),
				membership == null ? null : membership.getLeftAt(), portfolio.getCashBalance(), totalValue);
	}

	private DtoHolding toDto(Holding holding) {
		Instrument instrument = holding.getInstrument();
		BigDecimal gainPerShare = instrument.getCurrentPrice().subtract(holding.getAvgCost());
		return new DtoHolding(instrument.getId(), instrument.getSymbol(), instrument.getName(),
				instrument.getMarket().getCode(), holding.getQuantity(), holding.getReservedQuantity(),
				holding.getQuantity() - holding.getReservedQuantity(), holding.getAvgCost(),
				instrument.getCurrentPrice(), marketValue(holding), money(gainPerShare, holding.getQuantity()),
				// Önce 100 ile çarpılır, sonra bölünür: tek yuvarlama olur. avgCost 0 olamaz, fiyat en az 0,0001'dir.
				gainPerShare.movePointRight(2).divide(holding.getAvgCost(), 2, RoundingMode.HALF_UP));
	}

	// Yuvarlanmış satırların toplamı: ekrandaki pozisyonları toplayan kullanıcı aynı sayıyı bulur (INV-03).
	private static BigDecimal holdingsValue(List<Holding> holdings) {
		return holdings.stream().map(PortfolioServiceImpl::marketValue).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
	}

	private static BigDecimal marketValue(Holding holding) {
		return money(holding.getInstrument().getCurrentPrice(), holding.getQuantity());
	}

	// Para 2 hane, HALF_UP (NFR-API-07).
	private static BigDecimal money(BigDecimal unit, int quantity) {
		return unit.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
	}
}
