// P-13.9 – AI ajanı yazdı: LeagueServiceImpl#list içinde fark edilmeyen 4 bozmayı yakalar
package com.muhammedsabri.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueSummary;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueStatus;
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
class LeagueServiceImplListTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final Long USER_ID = 1L;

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

	private Clock clock;
	private LeagueServiceImpl leagueService;

	@BeforeEach
	void setUp() {
		ZoneId istanbul = ZoneId.of("Europe/Istanbul");
		clock = Clock.fixed(NOW.atZone(istanbul).toInstant(), istanbul);
		leagueService = new LeagueServiceImpl(
				leagueRepository,
				leagueMemberRepository,
				portfolioRepository,
				marketRepository,
				userRepository,
				portfolioService,
				orderService,
				notificationService,
				clock
		);
	}

	@Test
	@DisplayName("FR-LGE-10 scope all iken bütün ligler listelenir ve sonuç null dönmez")
	void listAllLeagues() {
		DtoLeagueQueryIU query = new DtoLeagueQueryIU("all");
		DtoPageIU pageIU = new DtoPageIU(0, 10);

		League league = new League();
		league.setId(10L);
		league.setName("Test Lig");
		league.setStartingBalance(BigDecimal.valueOf(10000));
		league.setStartAt(NOW.plusDays(1));
		league.setEndAt(NOW.plusDays(10));
		league.setStatus(LeagueStatus.PENDING);
		User owner = new User();
		owner.setId(USER_ID);
		league.setOwner(owner);

		Page<League> page = new PageImpl<>(List.of(league));

		when(leagueRepository.findAll(any(Pageable.class))).thenReturn(page);
		when(leagueMemberRepository.countMembers(any())).thenReturn(List.of());
		when(leagueMemberRepository.findByUserIdAndLeagueIdIn(eq(USER_ID), any())).thenReturn(List.of());

		DtoPage<DtoLeagueSummary> result = leagueService.list(USER_ID, query, pageIU);

		assertThat(result).isNotNull();
		assertThat(result.content()).hasSize(1);
		assertThat(result.content().get(0).name()).isEqualTo("Test Lig");
	}

	@Test
	@DisplayName("FR-LGE-10 scope mine iken kullanıcının ligleri listelenir")
	void listMineLeagues() {
		DtoLeagueQueryIU query = new DtoLeagueQueryIU("mine");
		DtoPageIU pageIU = new DtoPageIU(0, 10);

		League league = new League();
		league.setId(11L);
		league.setName("Benim Ligim");
		league.setStartingBalance(BigDecimal.valueOf(5000));
		league.setStartAt(NOW.plusDays(1));
		league.setEndAt(NOW.plusDays(5));
		league.setStatus(LeagueStatus.PENDING);
		User owner = new User();
		owner.setId(USER_ID);
		league.setOwner(owner);

		Page<League> page = new PageImpl<>(List.of(league));

		when(leagueRepository.findByMember(eq(USER_ID), any(Pageable.class))).thenReturn(page);
		when(leagueMemberRepository.countMembers(any())).thenReturn(List.of());
		when(leagueMemberRepository.findByUserIdAndLeagueIdIn(eq(USER_ID), any())).thenReturn(List.of());

		DtoPage<DtoLeagueSummary> result = leagueService.list(USER_ID, query, pageIU);

		assertThat(result).isNotNull();
		assertThat(result.content()).hasSize(1);
		assertThat(result.content().get(0).name()).isEqualTo("Benim Ligim");
	}
}
