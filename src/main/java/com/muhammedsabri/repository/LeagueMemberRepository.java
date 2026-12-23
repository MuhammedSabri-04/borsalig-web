// P-4.3 – LeagueMember repository'si, P-7.2 – kullanıcının üyelikleri, P-7.3 – ligden ayrılmış mı, P-8.2 – ligin üyeleri
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.LeagueMember;

public interface LeagueMemberRepository extends JpaRepository<LeagueMember, Long> {

	List<LeagueMember> findByUserIdAndLeagueIdIn(Long userId, Collection<Long> leagueIds);

	// Kullanıcı süren ligden ayrılmış mı (FR-LGE-23).
	boolean existsByLeagueIdAndUserIdAndLeftAtIsNotNull(Long leagueId, Long userId);

	Optional<LeagueMember> findByLeagueIdAndUserId(Long leagueId, Long userId);

	// Ayrılmamış üyeler, katılma sırasıyla. Kullanıcılar aynı sorguda gelir, yoksa her üye için ayrı sorgu atılırdı.
	@EntityGraph(attributePaths = "user")
	List<LeagueMember> findByLeagueIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(Long leagueId);

	// Listedeki bütün liglerin üye sayısı tek sorguda.
	@Query("""
			select m.league.id as leagueId, count(m) as memberCount from LeagueMember m
			where m.league.id in :leagueIds and m.leftAt is null
			group by m.league.id""")
	List<MemberCount> countMembers(Collection<Long> leagueIds);

	interface MemberCount {

		Long getLeagueId();

		int getMemberCount();
	}
}
