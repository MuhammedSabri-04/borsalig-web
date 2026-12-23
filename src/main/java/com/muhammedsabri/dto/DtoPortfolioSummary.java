// P-7.2 – Portföy listesindeki bir satır (FR-PRT-02)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.LeagueStatus;

// Kişisel portföyde dört lig alanı null'dır. İstemci emir verilebilirliğini buradan anlar: kişisel portföy,
// ya da leagueStatus ACTIVE ve leftAt boş (mobil B17).
public record DtoPortfolioSummary(Long id, Long leagueId, String leagueName, LeagueStatus leagueStatus,
		LocalDateTime leftAt, BigDecimal cashBalance, BigDecimal totalValue) {
}
