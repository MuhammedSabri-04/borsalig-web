// P-8.6 – Lig kuralları: tarih, piyasa, davet kodu, düzenleme, silme, katılma, üye çıkarma, ayrılma, sıralama ve bitiş
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoLeagueRank;
import com.muhammedsabri.dto.DtoLeagueUpdateIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.LeagueStatus;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.service.IPortfolioService;
import com.muhammedsabri.service.impl.LeagueServiceImpl;

@ExtendWith(MockitoExtension.class)
class LeagueServiceImplTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final Long OWNER = 1L;
	private static final Long OTHER = 2L;
	private static final Long LEAGUE = 5L;
	private static final Long PORTFOLIO = 7L;
	private static final String CODE = "ABCD2345";

	@Mock
	private LeagueRepository leagueRepository;
	@Mock
	private LeagueMemberRepository leagueMemberRepository;
	@Mock
	private PortfolioRepository portfolioRepository;
	@Mock
	private MarketRepository marketRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private IPortfolioService portfolioService;
	@Mock
	private IOrderService orderService;
	@Mock
	private INotificationService notificationService;

	private LeagueServiceImpl service;

	private final Market bist = market(1L, "BIST", true);
	private final Market crypto = market(2L, "CRYPTO", true);
	private final Market closed = market(3L, "KAPALI", false);

	@BeforeEach
	void setUp() {
		ZoneId istanbul = ZoneId.of("Europe/Istanbul");
		// Karşılaştırmalar saniye hassasiyetindedir, saat bu yüzden küsuratlı.
		service = new LeagueServiceImpl(leagueRepository, leagueMemberRepository, portfolioRepository, marketRepository,
				userRepository, portfolioService, orderService, notificationService, Clock.fixed(NOW.plusNanos(987_654_321).atZone(istanbul).toInstant(), istanbul));
		lenient().when(marketRepository.findAllByOrderById()).thenReturn(List.of(bist, crypto, closed));
		lenient().when(userRepository.getReferenceById(OWNER)).thenReturn(user(OWNER));
		lenient().when(userRepository.getReferenceById(OTHER)).thenReturn(user(OTHER));
	}

	// ---- Kurma ----

	@Test
	@DisplayName("FR-LGE-01 / INV-04 kuran kişi OWNER üye olur, portföyü ligin başlangıç bakiyesiyle açılır")
	void kurma() {
		create(NOW.plusHours(1), NOW.plusHours(2), "BIST", "CRYPTO", "BIST");

		League league = savedLeague();
		assertThat(league.getOwner().getId()).isEqualTo(OWNER);
		assertThat(league.getStartingBalance()).isEqualTo("50000.00");
		assertThat(league.getMarkets()).containsExactlyInAnyOrder(bist, crypto);
		ArgumentCaptor<LeagueMember> member = ArgumentCaptor.forClass(LeagueMember.class);
		verify(leagueMemberRepository).save(member.capture());
		assertThat(member.getValue().getRole()).isEqualTo(LeagueMemberRole.OWNER);
		assertThat(member.getValue().getJoinedAt()).isEqualTo(NOW);
		ArgumentCaptor<Portfolio> portfolio = ArgumentCaptor.forClass(Portfolio.class);
		verify(portfolioRepository).save(portfolio.capture());
		assertThat(portfolio.getValue().getLeague()).isSameAs(league);
		assertThat(portfolio.getValue().getCashBalance()).isEqualTo("50000.00");
		assertThat(portfolio.getValue().getStartingBalance()).isEqualTo("50000.00");
		assertThat(portfolio.getValue().getReservedCash()).isZero();
	}

	@Test
	@DisplayName("FR-LGE-01 yasaklı listedeki adla lig kurulamaz")
	void yasakliAd() {
		assertThat(errorOf(() -> service.create(OWNER, new DtoLeagueCreateIU("BorsaLig", new BigDecimal("50000"),
				NOW.plusHours(1), NOW.plusHours(2), List.of("BIST"))))).isEqualTo(MessageType.BUSINESS_RULE);
	}

	@Test
	@DisplayName("FR-LGE-01 davet kodu 8 karakterdir ve karışan 0, O, 1, I, L karakterlerini içermez")
	void davetKodu() {
		for (int i = 0; i < 200; i++) {
			create(NOW.plusHours(1), NOW.plusHours(2), "BIST");
		}

		ArgumentCaptor<League> leagues = ArgumentCaptor.forClass(League.class);
		verify(leagueRepository, times(200)).save(leagues.capture());
		assertThat(leagues.getAllValues()).extracting(League::getInviteCode).doesNotHaveDuplicates()
				.allSatisfy(code -> assertThat(code).matches("[A-HJKMNP-Z2-9]{8}"));
	}

	@Test
	@DisplayName("FR-LGE-01 üretilen kod başka bir ligdeyse yenisi üretilir")
	void kayitliKod() {
		when(leagueRepository.existsByInviteCode(anyString())).thenReturn(true, false);

		create(NOW.plusHours(1), NOW.plusHours(2), "BIST");

		ArgumentCaptor<String> tried = ArgumentCaptor.forClass(String.class);
		verify(leagueRepository, times(2)).existsByInviteCode(tried.capture());
		assertThat(savedLeague().getInviteCode()).isEqualTo(tried.getAllValues().getLast())
				.isNotEqualTo(tried.getAllValues().getFirst());
	}

	// ---- Tarih ve piyasa ----

	@Test
	@DisplayName("FR-LGE-02 başlangıç gelecekte ve en geç bir yıl içindedir: şimdi ret, 1 sn sonrası ve tam 1 yıl kabul")
	void baslangicSiniri() {
		assertFieldError("startAt", "Başlangıç zamanı gelecekte olmalı", NOW, NOW.plusHours(1));
		assertFieldError("startAt", "Lig en geç bir yıl içinde başlamalı", NOW.plusYears(1).plusSeconds(1),
				NOW.plusYears(1).plusDays(1));

		create(NOW.plusSeconds(1), NOW.plusHours(1), "BIST");
		create(NOW.plusYears(1), NOW.plusYears(1).plusDays(1), "BIST");
		verify(leagueRepository, times(2)).save(any());
	}

	@Test
	@DisplayName("FR-LGE-02 bitiş başlangıçtan sonradır ve lig en fazla bir yıl sürer, tam 1 yıl kabul")
	void bitisSiniri() {
		LocalDateTime start = NOW.plusDays(1);
		assertFieldError("endAt", "Bitiş zamanı başlangıçtan sonra olmalı", start, start);
		assertFieldError("endAt", "Bitiş zamanı başlangıçtan sonra olmalı", start, start.minusHours(1));
		assertFieldError("endAt", "Lig en fazla bir yıl sürebilir", start, start.plusYears(1).plusSeconds(1));
		// Saniyenin altı atılır: aynı saniyedeki bitiş, başlangıçla aynı andır.
		assertFieldError("endAt", "Bitiş zamanı başlangıçtan sonra olmalı", start, start.plusNanos(500_000_000));

		create(start, start.plusSeconds(1), "BIST");
		create(start, start.plusYears(1), "BIST");
		verify(leagueRepository, times(2)).save(any());
	}

	@Test
	@DisplayName("FR-LGE-02 bilinmeyen piyasa 404, pasif piyasa 422 alır, lig kaydedilmez")
	void piyasaKurallari() {
		assertThat(errorOf(() -> create(NOW.plusHours(1), NOW.plusHours(2), "BIST", "YOK")))
				.isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(errorOf(() -> create(NOW.plusHours(1), NOW.plusHours(2), (String) null)))
				.isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(errorOf(() -> create(NOW.plusHours(1), NOW.plusHours(2), "BIST", "KAPALI")))
				.isEqualTo(MessageType.BUSINESS_RULE);
		verify(leagueRepository, never()).save(any());
	}

	// ---- Düzenleme ve silme ----

	@Test
	@DisplayName("FR-LGE-07 OWNER başlamamış ligin adını, tarihlerini ve piyasalarını değiştirir")
	void duzenleme() {
		League league = league(NOW.plusHours(1));

		service.update(OWNER, LEAGUE, update("Yeni Ad", null, "CRYPTO"));

		assertThat(league.getName()).isEqualTo("Yeni Ad");
		assertThat(league.getStartAt()).isEqualTo(NOW.plusDays(2));
		assertThat(league.getEndAt()).isEqualTo(NOW.plusDays(3));
		assertThat(league.getMarkets()).containsExactly(crypto);
	}

	@Test
	@DisplayName("FR-LGE-07 / INV-04 başlangıç bakiyesi değiştirilemez; aynı tutar (50000 ve 50000.00) sorun değildir")
	void bakiyeDegismez() {
		League league = league(NOW.plusHours(1));

		assertThat(errorOf(() -> service.update(OWNER, LEAGUE, update("Yeni Ad", "50000.01", "BIST"))))
				.isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(league.getName()).isEqualTo("Deneme Ligi");

		service.update(OWNER, LEAGUE, update("Yeni Ad", "50000", "BIST"));
		assertThat(league.getName()).isEqualTo("Yeni Ad");
		assertThat(league.getStartingBalance()).isEqualTo("50000.00");
	}

	@Test
	@DisplayName("FR-LGE-02 ligde zaten olan piyasa sonradan pasifleştiyse düzenlemede kalabilir, yeni pasif piyasa eklenemez")
	void pasiflesenPiyasa() {
		League league = league(NOW.plusHours(1));
		assertThat(errorOf(() -> service.update(OWNER, LEAGUE, update("Yeni Ad", null, "BIST", "KAPALI"))))
				.isEqualTo(MessageType.BUSINESS_RULE);

		bist.setActive(false);
		service.update(OWNER, LEAGUE, update("Yeni Ad", null, "BIST", "CRYPTO"));
		assertThat(league.getMarkets()).containsExactlyInAnyOrder(bist, crypto);
	}

	@Test
	@DisplayName("FR-LGE-08 / FR-LGE-21 tam başlangıç anında düzenleme ve silme 422 alır, bir saniye önce kabul edilir")
	void baslangicAni() {
		League league = league(NOW);
		assertThat(errorOf(() -> service.update(OWNER, LEAGUE, update("Yeni Ad", null, "BIST"))))
				.isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(errorOf(() -> service.delete(OWNER, LEAGUE))).isEqualTo(MessageType.BUSINESS_RULE);
		verify(leagueRepository, never()).delete(any());

		league.setStartAt(NOW.plusSeconds(1));
		service.delete(OWNER, LEAGUE);
		verify(leagueRepository).delete(league);
		service.update(OWNER, LEAGUE, update("Yeni Ad", null, "BIST"));
		assertThat(league.getName()).isEqualTo("Yeni Ad");
	}

	@Test
	@DisplayName("FR-LGE-08 / FR-LGE-21 OWNER olmayan 403, olmayan lig 404 alır")
	void sadeceOwner() {
		league(NOW.plusHours(1));
		when(leagueRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

		assertThat(errorOf(() -> service.update(OTHER, LEAGUE, update("Yeni Ad", null, "BIST"))))
				.isEqualTo(MessageType.FORBIDDEN);
		assertThat(errorOf(() -> service.delete(OTHER, LEAGUE))).isEqualTo(MessageType.FORBIDDEN);
		assertThat(errorOf(() -> service.delete(OWNER, 99L))).isEqualTo(MessageType.NO_RECORD_EXIST);
		verify(leagueRepository, never()).delete(any());
	}

	// ---- Katılma ----

	@Test
	@DisplayName("FR-LGE-03 / INV-04 küçük harfli kod kabul edilir, MEMBER üyelik ve ligin bakiyesiyle portföy açılır")
	void katilma() {
		League league = league(NOW.plusHours(1));

		service.join(OTHER, new DtoLeagueJoinIU(" abcd2345 "));

		ArgumentCaptor<LeagueMember> member = ArgumentCaptor.forClass(LeagueMember.class);
		verify(leagueMemberRepository).save(member.capture());
		assertThat(member.getValue().getLeague()).isSameAs(league);
		assertThat(member.getValue().getUser().getId()).isEqualTo(OTHER);
		assertThat(member.getValue().getRole()).isEqualTo(LeagueMemberRole.MEMBER);
		assertThat(member.getValue().getJoinedAt()).isEqualTo(NOW);
		ArgumentCaptor<Portfolio> portfolio = ArgumentCaptor.forClass(Portfolio.class);
		verify(portfolioRepository).save(portfolio.capture());
		assertThat(portfolio.getValue().getUser().getId()).isEqualTo(OTHER);
		assertThat(portfolio.getValue().getCashBalance()).isEqualTo("50000.00");
	}

	@Test
	@DisplayName("FR-LGE-05 / FR-LGE-04 tam başlangıç anında katılma 422, bir saniye önce kabul; olmayan kod 404")
	void katilmaSiniri() {
		League league = league(NOW);
		assertThat(errorOf(this::join)).isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(errorOf(() -> service.join(OTHER, new DtoLeagueJoinIU("ABCD2346"))))
				.isEqualTo(MessageType.NO_RECORD_EXIST);
		verify(leagueMemberRepository, never()).save(any());
		verify(portfolioRepository, never()).save(any());

		league.setStartAt(NOW.plusSeconds(1));
		join();
		verify(leagueMemberRepository).save(any());
	}

	@Test
	@DisplayName("FR-LGE-06 / FR-LGE-23 üye ikinci kez katılınca 409 alır; süren ligden ayrılmış kişi üye değildir, 422 alır")
	void ikinciKatilma() {
		LeagueMember member = member(league(NOW), OTHER, LeagueMemberRole.MEMBER);
		assertThat(errorOf(this::join)).isEqualTo(MessageType.CONFLICT);

		member.setLeftAt(NOW);
		assertThat(errorOf(this::join)).isEqualTo(MessageType.BUSINESS_RULE);
		verify(leagueMemberRepository, never()).save(any());
	}

	// ---- Üye çıkarma ----

	@Test
	@DisplayName("FR-LGE-09 OWNER üyeyi çıkarınca üyelik ve lig portföyü silinir, davet kodu yenilenir")
	void uyeCikarma() {
		League league = league(NOW.plusSeconds(1));
		LeagueMember member = member(league, OTHER, LeagueMemberRole.MEMBER);
		Portfolio portfolio = portfolio(OTHER);

		service.removeMember(OWNER, LEAGUE, OTHER);

		verify(leagueMemberRepository).delete(member);
		verify(portfolioRepository).delete(portfolio);
		assertThat(league.getInviteCode()).isNotEqualTo(CODE).matches("[A-HJKMNP-Z2-9]{8}");
	}

	@Test
	@DisplayName("FR-LGE-09 kendini çıkarma 422, üye olmayan 404, OWNER olmayan 403, tam başlangıç anında 422; kod aynı kalır")
	void uyeCikarilamaz() {
		League league = league(NOW.plusSeconds(1));
		assertThat(errorOf(() -> service.removeMember(OWNER, LEAGUE, OWNER))).isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(errorOf(() -> service.removeMember(OWNER, LEAGUE, OTHER))).isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(errorOf(() -> service.removeMember(OTHER, LEAGUE, 3L))).isEqualTo(MessageType.FORBIDDEN);
		league.setStartAt(NOW);
		assertThat(errorOf(() -> service.removeMember(OWNER, LEAGUE, OTHER))).isEqualTo(MessageType.BUSINESS_RULE);

		verify(leagueMemberRepository, never()).delete(any());
		assertThat(league.getInviteCode()).isEqualTo(CODE);
	}

	// ---- Ayrılma ----

	@Test
	@DisplayName("FR-LGE-22 başlamamış ligden ayrılınca üyelik ve portföy silinir, davet kodu aynı kalır")
	void baslamamisLigdenAyrilma() {
		League league = league(NOW.plusSeconds(1));
		LeagueMember member = member(league, OTHER, LeagueMemberRole.MEMBER);
		Portfolio portfolio = portfolio(OTHER);

		service.leave(OTHER, LEAGUE);

		verify(leagueMemberRepository).delete(member);
		verify(portfolioRepository).delete(portfolio);
		verifyNoInteractions(orderService);
		assertThat(league.getInviteCode()).isEqualTo(CODE);
	}

	@Test
	@DisplayName("FR-LGE-23 süren ligden ayrılınca leftAt dolar, bekleyen emirler iptal edilir, üyelik ve portföy silinmez")
	void surenLigdenAyrilma() {
		LeagueMember member = member(league(NOW), OTHER, LeagueMemberRole.MEMBER);
		portfolio(OTHER);

		service.leave(OTHER, LEAGUE);

		assertThat(member.getLeftAt()).isEqualTo(NOW);
		verify(orderService).cancelPendingOrders(List.of(PORTFOLIO));
		verify(leagueMemberRepository, never()).delete(any());
		verify(portfolioRepository, never()).delete(any());
	}

	@Test
	@DisplayName("FR-LGE-24 OWNER ve tam bitiş anında üye 422; üye olmayan, zaten ayrılmış ve olmayan lig 404 alır")
	void ayrilamaz() {
		League league = league(NOW.minusDays(1));
		member(league, OWNER, LeagueMemberRole.OWNER);
		LeagueMember member = member(league, OTHER, LeagueMemberRole.MEMBER);
		when(leagueRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

		assertThat(errorOf(() -> service.leave(OWNER, LEAGUE))).isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(errorOf(() -> service.leave(3L, LEAGUE))).isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(errorOf(() -> service.leave(OTHER, 99L))).isEqualTo(MessageType.NO_RECORD_EXIST);
		league.setEndAt(NOW);
		assertThat(errorOf(() -> service.leave(OTHER, LEAGUE))).isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(member.getLeftAt()).isNull();

		league.setEndAt(NOW.plusSeconds(1));
		member.setLeftAt(NOW.minusHours(1));
		assertThat(errorOf(() -> service.leave(OTHER, LEAGUE))).isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(member.getLeftAt()).isEqualTo(NOW.minusHours(1));
		verifyNoInteractions(orderService);
	}

	// ---- Sıralama ----

	@Test
	@DisplayName("FR-LGE-12 / INV-05 105.000 (10:00), 105.000 (09:00), 98.000 → önce katılan B 1., A 2., C 3.")
	void siralama() {
		rankedLeague(LeagueStatus.PENDING, "100000.00");
		LeagueMember a = rankedMember(1L, NOW);
		LeagueMember b = rankedMember(2L, NOW.minusHours(1));
		LeagueMember c = rankedMember(3L, NOW.minusHours(2));
		members(a, b, c);
		currentValues("105000.00", "105000.00", "98000.00");

		assertThat(service.ranking(LEAGUE)).containsExactly(
				new DtoLeagueRank(1, 2L, "Ali", new BigDecimal("105000.00"), new BigDecimal("5000.00"), NOW.minusHours(1)),
				new DtoLeagueRank(2, 1L, "Ali", new BigDecimal("105000.00"), new BigDecimal("5000.00"), NOW),
				new DtoLeagueRank(3, 3L, "Ali", new BigDecimal("98000.00"), new BigDecimal("-2000.00"), NOW.minusHours(2)));
	}

	@Test
	@DisplayName("FR-LGE-12 değer ve katılma zamanı aynıysa önce kaydolan öndedir, sıra numarası tekrarlanmaz")
	void tamEsitlik() {
		rankedLeague(LeagueStatus.PENDING, "100000.00");
		members(rankedMember(2L, NOW), rankedMember(1L, NOW));
		currentValues("100000.00", "100000.00");

		assertThat(service.ranking(LEAGUE)).extracting(DtoLeagueRank::rank, DtoLeagueRank::userId)
				.containsExactly(tuple(1, 1L), tuple(2, 2L));
	}

	@Test
	@DisplayName("FR-LGE-16 bitmiş ligde kayıtlı bitiş değerleri kullanılır, güncel fiyata hiç bakılmaz")
	void bitmisLiginSiralamasi() {
		rankedLeague(LeagueStatus.FINISHED, "100000.00");
		LeagueMember a = rankedMember(1L, NOW);
		LeagueMember b = rankedMember(2L, NOW);
		a.setFinalValue(new BigDecimal("99000.00"));
		b.setFinalValue(new BigDecimal("101000.00"));
		members(a, b);

		assertThat(service.ranking(LEAGUE)).extracting(DtoLeagueRank::userId, DtoLeagueRank::totalValue)
				.containsExactly(tuple(2L, new BigDecimal("101000.00")), tuple(1L, new BigDecimal("99000.00")));
		verifyNoInteractions(portfolioService);
	}

	@Test
	@DisplayName("FR-LGE-13 / FR-LGE-15 süresi dolmuş ama henüz bitirilmemiş ligde güncel değer kullanılır")
	void bitirilmemisLiginSiralamasi() {
		League league = rankedLeague(LeagueStatus.PENDING, "100000.00");
		league.setEndAt(NOW.minusSeconds(3));
		members(rankedMember(1L, NOW));
		currentValues("100500.00");

		assertThat(service.ranking(LEAGUE)).extracting(DtoLeagueRank::totalValue)
				.containsExactly(new BigDecimal("100500.00"));
	}

	@Test
	@DisplayName("FR-LGE-12 olmayan ligin sıralaması 404 alır")
	void olmayanLiginSiralamasi() {
		assertThat(errorOf(() -> service.ranking(99L))).isEqualTo(MessageType.NO_RECORD_EXIST);
	}

	// ---- Bitiş ----

	// Portföy 104, süren ligden ayrılmış 4 numaralı kullanıcınındır: üyeler sorgusunda yoktur.
	@Test
	@DisplayName("FR-LGE-15 / FR-NTF-05 / FR-TRD-24 kazanan 1. sıradakidir, her üyenin değeri yazılır, bir bildirim gider")
	void bitis() {
		League league = rankedLeague(LeagueStatus.PENDING, "100000.00");
		league.setEndAt(NOW);
		LeagueMember a = rankedMember(1L, NOW);
		LeagueMember b = rankedMember(2L, NOW.minusHours(1));
		LeagueMember c = rankedMember(3L, NOW.minusHours(2));
		b.getUser().setDisplayName("Berna");
		members(a, b, c);
		currentValues("105000.00", "105000.00", "98000.00", "200000.00");

		service.finish(LEAGUE);

		assertThat(league.getStatus()).isEqualTo(LeagueStatus.FINISHED);
		assertThat(league.getWinner()).isSameAs(b.getUser());
		assertThat(league.getEndAt()).isEqualTo(NOW);
		assertThat(a.getFinalValue()).isEqualTo("105000.00");
		assertThat(b.getFinalValue()).isEqualTo("105000.00");
		assertThat(c.getFinalValue()).isEqualTo("98000.00");
		verify(orderService).cancelPendingOrders(List.of(101L, 102L, 103L, 104L));
		for (LeagueMember member : List.of(a, b, c)) {
			verify(notificationService).notify(member.getUser(), NotificationType.LEAGUE_FINISHED, "Lig bitti",
					"Deneme Ligi ligi bitti. Kazanan: Berna");
		}
		verifyNoMoreInteractions(notificationService);
	}

	@Test
	@DisplayName("FR-LGE-17 bitmiş lig için ikinci çağrı hiçbir şey yapmaz")
	void ikinciBitis() {
		rankedLeague(LeagueStatus.FINISHED, "100000.00");

		service.finish(LEAGUE);

		verifyNoInteractions(leagueMemberRepository, portfolioRepository, portfolioService, orderService,
				notificationService);
	}

	@Test
	@DisplayName("FR-LGE-19 başlamamış lig 422, olmayan lig 404 alır; tam başlangıç anında lig bitirilebilir")
	void bitirilemez() {
		League league = rankedLeague(LeagueStatus.PENDING, "100000.00");
		when(leagueRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
		league.setStartAt(NOW.plusSeconds(1));
		assertThat(errorOf(() -> service.finish(LEAGUE))).isEqualTo(MessageType.BUSINESS_RULE);
		assertThat(errorOf(() -> service.finish(99L))).isEqualTo(MessageType.NO_RECORD_EXIST);
		assertThat(league.getStatus()).isEqualTo(LeagueStatus.PENDING);

		league.setStartAt(NOW);
		members(rankedMember(1L, NOW));
		currentValues("100000.00");
		service.finish(LEAGUE);
		assertThat(league.getStatus()).isEqualTo(LeagueStatus.FINISHED);
	}

	// ---- Yardımcılar ----

	private League rankedLeague(LeagueStatus savedStatus, String startingBalance) {
		League league = league(NOW.minusDays(1));
		league.setStatus(savedStatus);
		league.setStartingBalance(new BigDecimal(startingBalance));
		lenient().when(leagueRepository.findById(LEAGUE)).thenReturn(Optional.of(league));
		return league;
	}

	// Üyelik id'si kullanıcının id'siyle aynı.
	private static LeagueMember rankedMember(Long userId, LocalDateTime joinedAt) {
		LeagueMember member = new LeagueMember();
		member.setId(userId);
		member.setUser(user(userId));
		member.setJoinedAt(joinedAt);
		return member;
	}

	private void members(LeagueMember... members) {
		when(leagueMemberRepository.findByLeagueIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(LEAGUE))
				.thenReturn(List.of(members));
	}

	// Sırayla 1, 2, 3 numaralı kullanıcıların lig portföylerinin değeri. Portföy id'si = 100 + kullanıcı id'si.
	private void currentValues(String... values) {
		List<Portfolio> portfolios = new ArrayList<>();
		Map<Long, BigDecimal> totalValues = new HashMap<>();
		for (long userId = 1; userId <= values.length; userId++) {
			Portfolio portfolio = new Portfolio();
			portfolio.setId(100 + userId);
			portfolio.setUser(user(userId));
			portfolios.add(portfolio);
			totalValues.put(portfolio.getId(), new BigDecimal(values[(int) userId - 1]));
		}
		when(portfolioRepository.findByLeagueId(LEAGUE)).thenReturn(portfolios);
		when(portfolioService.totalValues(portfolios)).thenReturn(totalValues);
	}

	private void join() {
		service.join(OTHER, new DtoLeagueJoinIU(CODE));
	}

	private LeagueMember member(League league, Long userId, LeagueMemberRole role) {
		LeagueMember member = new LeagueMember();
		member.setLeague(league);
		member.setUser(user(userId));
		member.setRole(role);
		// lenient: aynı testte üye olmayan bir kullanıcıyla da çağrılabilir.
		lenient().when(leagueMemberRepository.findByLeagueIdAndUserId(LEAGUE, userId)).thenReturn(Optional.of(member));
		return member;
	}

	private Portfolio portfolio(Long userId) {
		Portfolio portfolio = new Portfolio();
		portfolio.setId(PORTFOLIO);
		when(portfolioRepository.findByUserIdAndLeagueId(userId, LEAGUE)).thenReturn(Optional.of(portfolio));
		return portfolio;
	}

	private void create(LocalDateTime startAt, LocalDateTime endAt, String... marketCodes) {
		// Arrays.asList: List.of null kabul etmez, istekte ise [null] gelebilir.
		service.create(OWNER, new DtoLeagueCreateIU("Deneme Ligi", new BigDecimal("50000"), startAt, endAt,
				Arrays.asList(marketCodes)));
	}

	private static DtoLeagueUpdateIU update(String name, String startingBalance, String... marketCodes) {
		return new DtoLeagueUpdateIU(name, startingBalance == null ? null : new BigDecimal(startingBalance),
				NOW.plusDays(2), NOW.plusDays(3), List.of(marketCodes));
	}

	private void assertFieldError(String field, String message, LocalDateTime startAt, LocalDateTime endAt) {
		assertThatThrownBy(() -> create(startAt, endAt, "BIST"))
				.isInstanceOfSatisfying(FieldValidationException.class, e -> {
					assertThat(e.getField()).isEqualTo(field);
					assertThat(e).hasMessage(message);
				});
	}

	private League savedLeague() {
		ArgumentCaptor<League> league = ArgumentCaptor.forClass(League.class);
		verify(leagueRepository).save(league.capture());
		return league.getValue();
	}

	private static MessageType errorOf(ThrowingCallable call) {
		BaseException[] error = new BaseException[1];
		assertThatThrownBy(call).isInstanceOfSatisfying(BaseException.class, e -> error[0] = e);
		return error[0].getMessageType();
	}

	// OWNER'ın kurduğu, BIST'te işlem yapılan kayıtlı lig.
	private League league(LocalDateTime startAt) {
		League league = new League();
		league.setId(LEAGUE);
		league.setName("Deneme Ligi");
		league.setOwner(user(OWNER));
		league.setStartingBalance(new BigDecimal("50000.00"));
		league.setInviteCode(CODE);
		league.setStartAt(startAt);
		league.setEndAt(NOW.plusDays(1));
		league.getMarkets().add(bist);
		lenient().when(leagueRepository.findByIdForUpdate(LEAGUE)).thenReturn(Optional.of(league));
		lenient().when(leagueRepository.findByInviteCodeForUpdate(CODE)).thenReturn(Optional.of(league));
		return league;
	}

	private static User user(Long id) {
		User user = new User();
		user.setId(id);
		user.setDisplayName("Ali");
		return user;
	}

	private static Market market(Long id, String code, boolean active) {
		Market market = new Market();
		market.setId(id);
		market.setCode(code);
		market.setActive(active);
		return market;
	}
}
