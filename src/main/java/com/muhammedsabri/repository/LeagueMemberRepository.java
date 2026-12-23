// P-4.3 – LeagueMember repository'si, P-7.2 – kullanıcının üyelikleri, P-7.3 – ligden ayrılmış mı
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.LeagueMember;

public interface LeagueMemberRepository extends JpaRepository<LeagueMember, Long> {

	List<LeagueMember> findByUserIdAndLeagueIdIn(Long userId, Collection<Long> leagueIds);

	// Kullanıcı süren ligden ayrılmış mı (FR-LGE-23).
	boolean existsByLeagueIdAndUserIdAndLeftAtIsNotNull(Long leagueId, Long userId);
}
