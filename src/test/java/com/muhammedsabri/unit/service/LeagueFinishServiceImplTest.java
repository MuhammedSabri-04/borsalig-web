// P-8.6 – Süresi dolan ligler: hangileri, hangi sırayla
package com.muhammedsabri.unit.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.service.ILeagueService;
import com.muhammedsabri.service.impl.LeagueFinishServiceImpl;

@ExtendWith(MockitoExtension.class)
class LeagueFinishServiceImplTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 18, 0);
	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	@Mock
	private LeagueRepository leagueRepository;
	@Mock
	private ILeagueService leagueService;

	@Test
	@DisplayName("FR-LGE-15 süresi dolan ligler sırayla bitirilir, birinin hatası sıradakini durdurmaz")
	void siraylaBitirilir() {
		when(leagueRepository.findDueIds(NOW)).thenReturn(List.of(30L, 10L, 20L));
		// lenient: metot başka lig id'leriyle de çağrılır.
		lenient().doThrow(new IllegalStateException("bildirim yazılamadı")).when(leagueService).finish(10L);

		new LeagueFinishServiceImpl(leagueRepository, leagueService,
				Clock.fixed(NOW.atZone(ISTANBUL).toInstant(), ISTANBUL)).finishDue();

		InOrder order = inOrder(leagueService);
		order.verify(leagueService).finish(30L);
		order.verify(leagueService).finish(10L);
		order.verify(leagueService).finish(20L);
	}
}
