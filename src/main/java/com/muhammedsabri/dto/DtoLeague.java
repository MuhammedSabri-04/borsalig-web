// P-8.2 – Lig detayı (FR-LGE-11)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.LeagueStatus;

// inviteCode sadece ayrılmamış üyeye dolu gelir. members ve memberCount ligden ayrılanları içermez.
// myRole ve leftAt isteği yapan kullanıcınındır (üye değilse null): istemci "Düzenle" ve "Ligden ayrıl" butonlarını
// status ile birlikte bunlara göre gösterir.
public record DtoLeague(Long id, String name, LeagueStatus status, LocalDateTime startAt, LocalDateTime endAt,
		BigDecimal startingBalance, String inviteCode, Long ownerId, String ownerName, List<DtoLeagueMarket> markets,
		List<DtoLeagueMember> members, int memberCount, LeagueMemberRole myRole, LocalDateTime leftAt) {
}
