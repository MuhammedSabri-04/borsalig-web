// P-4.3 – Portfolio repository'si, P-7.2 – kullanıcının portföyleri, P-8.1 – ligin portföyleri
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Portfolio;

public interface PortfolioRepository extends JpaRepository<Portfolio, Long> {

	// Kişisel portföy: league boş (FR-PRT-01).
	Optional<Portfolio> findByUserIdAndLeagueIsNull(Long userId);

	// leagueId null ise hepsi. left join: ligi olmayan kişisel portföy de gelsin. Kişisel portföy kayıtta
	// açıldığı için id sırasında ilk gelir.
	@Query("""
			select p from Portfolio p left join fetch p.league l
			where p.user.id = :userId and (:leagueId is null or l.id = :leagueId)
			order by p.id""")
	List<Portfolio> findByUser(Long userId, Long leagueId);

	// Portföy nesnesi okunmadan sadece ligi: emir önce ligi kilitler, portföyü ondan sonra okur. Kişisel portföyde boş.
	@Query("select p.league.id from Portfolio p where p.id = :portfolioId")
	Optional<Long> findLeagueId(Long portfolioId);

	List<Portfolio> findByLeagueId(Long leagueId);

	Optional<Portfolio> findByUserIdAndLeagueId(Long userId, Long leagueId);
}
