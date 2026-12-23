// P-8.2 – Lig üyesi (FR-LGE-11)
package com.muhammedsabri.dto;

import java.time.LocalDateTime;

import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.LeagueMemberRole;

// E-posta ve portföy id'si bilerek yok: ligi gören herkes üyeleri de görür (INV-07).
public record DtoLeagueMember(Long userId, String displayName, LeagueMemberRole role, LocalDateTime joinedAt) {

	public static DtoLeagueMember from(LeagueMember member) {
		return new DtoLeagueMember(member.getUser().getId(), member.getUser().getDisplayName(), member.getRole(),
				member.getJoinedAt());
	}
}
