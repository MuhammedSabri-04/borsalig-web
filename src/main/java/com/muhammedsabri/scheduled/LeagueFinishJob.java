// P-8.5 – Süresi dolan ligleri düzenli aralıkla bitiren görev (FR-LGE-15)
package com.muhammedsabri.scheduled;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.muhammedsabri.service.ILeagueFinishService;

import lombok.RequiredArgsConstructor;

// test ve ci'da ayar false, bu bean oluşmaz: ligi test kendisi bitirir (POST /api/test/leagues/{id}/finish).
@Component
@ConditionalOnProperty(name = "league-finish.enabled", havingValue = "true")
@RequiredArgsConstructor
public class LeagueFinishJob {

	private final ILeagueFinishService leagueFinishService;

	@Scheduled(fixedDelayString = "${league-finish.interval-seconds}", timeUnit = TimeUnit.SECONDS)
	public void finishDue() {
		leagueFinishService.finishDue();
	}
}
