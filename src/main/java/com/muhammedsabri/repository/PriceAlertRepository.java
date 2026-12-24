// P-4.3 – PriceAlert repository'si, P-9.3 – kullanıcının alarmları, P-9.4 – tetiklenen alarmlar, P-10.2 – kullanıcının alarmlarını silme
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.PriceAlert;

import jakarta.persistence.LockModeType;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

	// Varlıklar alarm başına değil, aynı sorguda okunur.
	@EntityGraph(attributePaths = "instrument")
	Page<PriceAlert> findByUserId(Long userId, Pageable pageable);

	// Bu varlıkların, yeni fiyatla koşulu sağlanan aktif alarmları. Eşitlik de tetikler (FR-ALR-02).
	// Kilit olmasa kullanıcının tam o anda sildiği alarm, fiyat değişikliğini de geri aldırırdı. Kilitle silinen
	// alarm sonuçta hiç gelmez, aynı anda değişen ikinci fiyat da alarmı artık pasif bulur.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select a from PriceAlert a
			where a.active = true and a.instrument.id in :instrumentIds
			  and ((a.condition = ABOVE and a.targetPrice <= a.instrument.currentPrice)
			    or (a.condition = BELOW and a.targetPrice >= a.instrument.currentPrice))
			order by a.id""")
	List<PriceAlert> lockTriggered(Collection<Long> instrumentIds);

	@Modifying
	@Query("delete from PriceAlert a where a.user.id = :userId")
	void deleteByUserId(Long userId);
}
