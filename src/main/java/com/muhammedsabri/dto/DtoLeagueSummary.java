// P-8.2 – Lig listesindeki bir satır (FR-LGE-10)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueStatus;

// status saate göredir (FR-LGE-25). memberCount ligden ayrılanları saymaz. leftAt isteği yapan kullanıcınındır:
// süren ligden ayrıldıysa dolu, üye ise ya da hiç üye olmadıysa null.
public record DtoLeagueSummary(Long id, String name, LeagueStatus status, LocalDateTime startAt, LocalDateTime endAt,
		BigDecimal startingBalance, int memberCount, LocalDateTime leftAt) {

	public static DtoLeagueSummary from(League league, LocalDateTime now, int memberCount, LocalDateTime leftAt) {
		return new DtoLeagueSummary(league.getId(), league.getName(), league.statusAt(now), league.getStartAt(),
				league.getEndAt(), league.getStartingBalance(), memberCount, leftAt);
	}
}
