// P-4.3 – League repository'si, P-8.1 – lig satırının kilitlenmesi, P-8.2 – liste, P-8.5 – süresi dolanlar, P-10.4 – süren lig sayısı
package com.muhammedsabri.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.League;

import jakarta.persistence.LockModeType;

// Kilit transaction bitince kendiliğinden bırakılır. Ligi veya üyeliği değiştiren ForUpdate alır ve herkesi bekletir,
// lig portföyüyle emir ForShare alır: emirler birbirini bekletmez ama lig biterken araya giremez (FR-TRD-24, INV-06).
public interface LeagueRepository extends JpaRepository<League, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select l from League l where l.id = :id")
	Optional<League> findByIdForUpdate(Long id);

	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select l from League l where l.id = :id")
	Optional<League> findByIdForShare(Long id);

	// Beklerken davet kodu yenilenirse sonuç boştur: PostgreSQL koşula kilitten sonra yeniden bakar (FR-LGE-09).
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select l from League l where l.inviteCode = :inviteCode")
	Optional<League> findByInviteCodeForUpdate(String inviteCode);

	boolean existsByInviteCode(String inviteCode);

	// Süresi dolmuş ama henüz bitirilmemiş ligler, önce biteni önce (FR-LGE-15).
	@Query("""
			select l.id from League l
			where l.status <> com.muhammedsabri.model.LeagueStatus.FINISHED and l.endAt <= :now
			order by l.endAt, l.id""")
	List<Long> findDueIds(LocalDateTime now);

	// League.statusAt'in ACTIVE kuralı. Kayıtlı durum hiçbir zaman ACTIVE olmaz, saatten hesaplanır (FR-LGE-25).
	@Query("""
			select count(l) from League l
			where l.status <> com.muhammedsabri.model.LeagueStatus.FINISHED and l.startAt <= :now and l.endAt > :now""")
	long countActive(LocalDateTime now);

	// Kullanıcının ligleri. Süren ligden ayrıldıysa üyelik kaydı durduğu için o lig de gelir (FR-LGE-10).
	@Query("select l from League l where exists (select 1 from LeagueMember m where m.league = l and m.user.id = :userId)")
	Page<League> findByMember(Long userId, Pageable pageable);
}
