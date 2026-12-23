// P-4.3 – League repository'si, P-8.1 – lig satırının kilitlenmesi
package com.muhammedsabri.repository;

import java.util.Optional;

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
}
