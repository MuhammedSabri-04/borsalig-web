// P-8.6 – Lig bitirme görevi
package com.muhammedsabri.unit.scheduled;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.scheduled.LeagueFinishJob;
import com.muhammedsabri.service.ILeagueFinishService;

@ExtendWith(MockitoExtension.class)
class LeagueFinishJobTest {

	@Mock
	private ILeagueFinishService leagueFinishService;
	@InjectMocks
	private LeagueFinishJob job;

	@Test
	@DisplayName("FR-LGE-15 görev her çalıştığında süresi dolan ligleri bitirir")
	void ligleriBitirir() {
		job.finishDue();

		verify(leagueFinishService).finishDue();
	}
}
