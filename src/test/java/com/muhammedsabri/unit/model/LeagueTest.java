// P-7.6 – Lig durumunun saatten hesaplanması
package com.muhammedsabri.unit.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueStatus;

class LeagueTest {

	private static final LocalDateTime START = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final LocalDateTime END = LocalDateTime.of(2026, 12, 28, 18, 0);

	@Test
	@DisplayName("FR-LGE-25 lig başlangıç anına kadar PENDING, başlangıç anından itibaren ACTIVE")
	void baslangicSiniri() {
		League league = league(LeagueStatus.PENDING);

		assertThat(league.statusAt(START.minusSeconds(1))).isEqualTo(LeagueStatus.PENDING);
		assertThat(league.statusAt(START)).isEqualTo(LeagueStatus.ACTIVE);
	}

	// Kayıtlı durum hâlâ PENDING: bitiş görevi henüz çalışmamış olsa da lig bitmiş görünür.
	@Test
	@DisplayName("FR-LGE-25 / FR-LGE-18 lig bitiş anından itibaren FINISHED, bitiş görevi çalışmamış olsa da")
	void bitisSiniri() {
		League league = league(LeagueStatus.PENDING);

		assertThat(league.statusAt(END.minusSeconds(1))).isEqualTo(LeagueStatus.ACTIVE);
		assertThat(league.statusAt(END)).isEqualTo(LeagueStatus.FINISHED);
	}

	@Test
	@DisplayName("FR-LGE-25 zamanından önce bitirilen lig, bitiş zamanı gelmemiş olsa da FINISHED")
	void erkenBitirilenLig() {
		League league = league(LeagueStatus.FINISHED);

		assertThat(league.statusAt(START.plusDays(1))).isEqualTo(LeagueStatus.FINISHED);
	}

	private static League league(LeagueStatus stored) {
		League league = new League();
		league.setStartAt(START);
		league.setEndAt(END);
		league.setStatus(stored);
		return league;
	}
}
