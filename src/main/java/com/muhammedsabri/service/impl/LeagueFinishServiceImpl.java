// P-8.5 – Süresi dolan ligler: hangileri, hangi sırayla
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.service.ILeagueFinishService;
import com.muhammedsabri.service.ILeagueService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// @Transactional bilerek YOK: her lig kendi transaction'ında biter (ILeagueService.finish), birinin hatası diğerlerini
// geri almaz. Ayrı sınıf olması da bu yüzden: aynı sınıf içinden çağrılan metotta @Transactional çalışmaz.
@Slf4j
@Service
@RequiredArgsConstructor
public class LeagueFinishServiceImpl implements ILeagueFinishService {

	private final LeagueRepository leagueRepository;
	private final ILeagueService leagueService;
	private final Clock clock;

	@Override
	public void finishDue() {
		for (Long leagueId : leagueRepository.findDueIds(LocalDateTime.now(clock))) {
			try {
				leagueService.finish(leagueId);
			} catch (RuntimeException e) {
				// Lig bitmemiş olarak kalır ve sonraki turda yeniden denenir. Bu arada emir yine verilemez (FR-LGE-18).
				log.error("Lig bitirilemedi, sonraki turda denenecek: {}", leagueId, e);
			}
		}
	}
}
