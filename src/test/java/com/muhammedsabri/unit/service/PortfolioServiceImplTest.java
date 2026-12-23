// P-7.6 – Portföy değerleme, sahiplik ve liste, P-8.6 – toplam değer
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoHolding;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPortfolio;
import com.muhammedsabri.dto.DtoPortfolioSummary;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Holding;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.LeagueStatus;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.HoldingRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.service.impl.PortfolioServiceImpl;

@ExtendWith(MockitoExtension.class)
class PortfolioServiceImplTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final Long OWNER = 1L;
	private static final Long OTHER = 2L;
	private static final Long PORTFOLIO = 10L;

	@Mock
	private PortfolioRepository portfolioRepository;
	@Mock
	private HoldingRepository holdingRepository;
	@Mock
	private LeagueMemberRepository leagueMemberRepository;
	@Mock
	private TradeRepository tradeRepository;

	private PortfolioServiceImpl service;

	@BeforeEach
	void setUp() {
		ZoneId istanbul = ZoneId.of("Europe/Istanbul");
		service = new PortfolioServiceImpl(portfolioRepository, holdingRepository, leagueMemberRepository,
				tradeRepository, Clock.fixed(NOW.atZone(istanbul).toInstant(), istanbul));
	}

	// Gereksinimdeki örnek: 10.000 ile başlayıp 100'den 10 adet alan (komisyon 2) kullanıcının hissesi 110'a çıkıyor.
	@Test
	@DisplayName("FR-PRT-04 / INV-03 değerler güncel fiyatla hesaplanır: toplam 10.098, pozisyon kârı 100, portföy kârı 98")
	void karDurumu() {
		DtoPortfolio portfolio = get(portfolio("10000.00", "8998.00", "0.00"), holding("THYAO", 10, 0, "100.0000", "110.0000"));

		DtoHolding holding = portfolio.holdings().getFirst();
		assertThat(holding.marketValue()).isEqualTo("1100.00");
		assertThat(holding.profitLoss()).isEqualTo("100.00");
		assertThat(holding.profitLossPercent()).isEqualTo("10.00");
		assertThat(portfolio.holdingsValue()).isEqualTo("1100.00");
		assertThat(portfolio.totalValue()).isEqualTo("10098.00");
		assertThat(portfolio.profitLoss()).isEqualTo("98.00");
	}

	@Test
	@DisplayName("FR-PRT-04 zararda K/Z ve yüzdesi eksidir: ortalama 110, fiyat 100, 15 adet → −150,00 ve −%9,09")
	void zararDurumu() {
		DtoHolding holding = get(portfolio("10000.00", "8000.00", "0.00"), holding("THYAO", 15, 0, "110.0000", "100.0000"))
				.holdings().getFirst();

		assertThat(holding.profitLoss()).isEqualTo("-150.00");
		assertThat(holding.profitLossPercent()).isEqualTo("-9.09");
	}

	// Yuvarlanmamış değerler toplansaydı 30,015 → 30,02 çıkar, ekrandaki üç satırın toplamını (30,03) tutmazdı.
	@Test
	@DisplayName("INV-03 / NFR-API-07 toplam değer, ekranda görünen yuvarlanmış satırların toplamıdır")
	void toplamSatirlariTutar() {
		DtoPortfolio portfolio = get(portfolio("100.00", "0.00", "0.00"), holding("A", 1, 0, "10.0000", "10.0050"),
				holding("B", 1, 0, "10.0000", "10.0050"), holding("C", 1, 0, "10.0000", "10.0050"));

		assertThat(portfolio.holdings()).extracting(DtoHolding::marketValue).containsOnly(new BigDecimal("10.01"));
		assertThat(portfolio.holdingsValue()).isEqualTo("30.03");
		assertThat(portfolio.totalValue()).isEqualTo("30.03");
	}

	@Test
	@DisplayName("FR-PRT-05 bloke nakit kullanılabilirden düşer ama toplam değere dahildir")
	void blokeNakit() {
		DtoPortfolio portfolio = get(portfolio("1000.00", "1000.00", "501.00"));

		assertThat(portfolio.reservedCash()).isEqualTo("501.00");
		assertThat(portfolio.availableCash()).isEqualTo("499.00");
		assertThat(portfolio.totalValue()).isEqualTo("1000.00");
		assertThat(portfolio.holdings()).isEmpty();
	}

	@Test
	@DisplayName("FR-PRT-05 bloke adet kullanılabilirden düşer, pozisyonun değerinden düşmez")
	void blokeAdet() {
		DtoHolding holding = get(portfolio("1000.00", "0.00", "0.00"), holding("THYAO", 10, 6, "100.0000", "100.0000"))
				.holdings().getFirst();

		assertThat(holding.quantity()).isEqualTo(10);
		assertThat(holding.reservedQuantity()).isEqualTo(6);
		assertThat(holding.availableQuantity()).isEqualTo(4);
		assertThat(holding.marketValue()).isEqualTo("1000.00");
	}

	@Test
	@DisplayName("FR-PRT-06 / INV-07 olmayan portföy 404, başkasının portföyü detayda ve işlem geçmişinde 403 alır")
	void sahiplik() {
		when(portfolioRepository.findById(PORTFOLIO)).thenReturn(Optional.of(portfolio("100.00", "100.00", "0.00")));
		when(portfolioRepository.findById(99L)).thenReturn(Optional.empty());

		assertThat(errorOf(() -> service.get(OWNER, 99L))).isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(errorOf(() -> service.get(OTHER, PORTFOLIO))).isEqualTo(MessageType.FORBIDDEN);
		assertThat(errorOf(() -> service.trades(OTHER, PORTFOLIO, new DtoPageIU(null, null))))
				.isEqualTo(MessageType.FORBIDDEN);
	}

	@Test
	@DisplayName("FR-PRT-02 kişisel portföyde lig alanları boştur, lig portföyünde durum saatten gelir ve leftAt taşınır")
	void listedeLigAlanlari() {
		Portfolio personal = portfolio("100000.00", "100000.00", "0.00");
		Portfolio leaguePortfolio = portfolio("50000.00", "49000.00", "0.00");
		leaguePortfolio.setId(11L);
		leaguePortfolio.setLeague(league());
		Holding holding = holding("THYAO", 10, 0, "100.0000", "110.0000");
		holding.setPortfolio(leaguePortfolio);
		when(portfolioRepository.findByUser(OWNER, null)).thenReturn(List.of(personal, leaguePortfolio));
		when(holdingRepository.findByPortfolioIdInOrderByInstrumentSymbol(List.of(PORTFOLIO, 11L)))
				.thenReturn(List.of(holding));
		when(leagueMemberRepository.findByUserIdAndLeagueIdIn(OWNER, List.of(5L)))
				.thenReturn(List.of(membership(leaguePortfolio.getLeague(), NOW.minusMinutes(5))));

		assertThat(service.list(OWNER, null)).containsExactly(
				new DtoPortfolioSummary(PORTFOLIO, null, null, null, null, new BigDecimal("100000.00"),
						new BigDecimal("100000.00")),
				new DtoPortfolioSummary(11L, 5L, "Deneme Ligi", LeagueStatus.ACTIVE, NOW.minusMinutes(5),
						new BigDecimal("49000.00"), new BigDecimal("50100.00")));
	}

	@Test
	@DisplayName("FR-PRT-02 üyelik kaydı o anda silinmişse liste yine döner, leftAt boş kalır")
	void uyelikKaydiYoksa() {
		Portfolio leaguePortfolio = portfolio("50000.00", "50000.00", "0.00");
		leaguePortfolio.setLeague(league());
		when(portfolioRepository.findByUser(OWNER, 5L)).thenReturn(List.of(leaguePortfolio));

		assertThat(service.list(OWNER, 5L)).singleElement().extracting(DtoPortfolioSummary::leftAt).isNull();
	}

	@Test
	@DisplayName("INV-03 / INV-05 toplam değer bloke nakdi içerir, pozisyonu olmayan portföyde nakde eşittir")
	void toplamDegerler() {
		Portfolio withHolding = portfolio("50000.00", "39980.00", "501.00");
		Portfolio cashOnly = portfolio("50000.00", "50000.00", "0.00");
		cashOnly.setId(11L);
		Holding holding = holding("THYAO", 100, 0, "100.0000", "101.2000");
		holding.setPortfolio(withHolding);
		when(holdingRepository.findByPortfolioIdInOrderByInstrumentSymbol(List.of(PORTFOLIO, 11L)))
				.thenReturn(List.of(holding));

		assertThat(service.totalValues(List.of(withHolding, cashOnly)))
				.isEqualTo(Map.of(PORTFOLIO, new BigDecimal("50100.00"), 11L, new BigDecimal("50000.00")));
	}

	private DtoPortfolio get(Portfolio portfolio, Holding... holdings) {
		when(portfolioRepository.findById(PORTFOLIO)).thenReturn(Optional.of(portfolio));
		when(holdingRepository.findByPortfolioIdInOrderByInstrumentSymbol(List.of(PORTFOLIO)))
				.thenReturn(List.of(holdings));
		return service.get(OWNER, PORTFOLIO);
	}

	private static MessageType errorOf(ThrowingCallable call) {
		BaseException[] error = new BaseException[1];
		assertThatThrownBy(call).isInstanceOfSatisfying(BaseException.class, e -> error[0] = e);
		return error[0].getMessageType();
	}

	private static Portfolio portfolio(String starting, String cash, String reserved) {
		User owner = new User();
		owner.setId(OWNER);
		Portfolio portfolio = new Portfolio();
		portfolio.setId(PORTFOLIO);
		portfolio.setUser(owner);
		portfolio.setStartingBalance(new BigDecimal(starting));
		portfolio.setCashBalance(new BigDecimal(cash));
		portfolio.setReservedCash(new BigDecimal(reserved));
		return portfolio;
	}

	private static Holding holding(String symbol, int quantity, int reserved, String avgCost, String price) {
		Market market = new Market();
		market.setCode("BIST");
		Instrument instrument = new Instrument();
		instrument.setId(7L);
		instrument.setSymbol(symbol);
		instrument.setMarket(market);
		instrument.setCurrentPrice(new BigDecimal(price));
		Holding holding = new Holding();
		holding.setInstrument(instrument);
		holding.setQuantity(quantity);
		holding.setReservedQuantity(reserved);
		holding.setAvgCost(new BigDecimal(avgCost));
		return holding;
	}

	// Kayıtlı durumu PENDING ama başlangıcı geçmiş: cevapta ACTIVE görünmeli (FR-LGE-25).
	private static League league() {
		League league = new League();
		league.setId(5L);
		league.setName("Deneme Ligi");
		league.setStartAt(NOW.minusHours(1));
		league.setEndAt(NOW.plusHours(1));
		return league;
	}

	private static LeagueMember membership(League league, LocalDateTime leftAt) {
		LeagueMember member = new LeagueMember();
		member.setLeague(league);
		member.setLeftAt(leftAt);
		return member;
	}
}
