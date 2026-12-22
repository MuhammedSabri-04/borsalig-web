// P-4.3 – Instrument repository'si, P-6.3 – fiyat değişikliği için kilitli okuma, P-6.4 – arama
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Instrument;

import jakarta.persistence.LockModeType;

public interface InstrumentRepository extends JpaRepository<Instrument, Long> {

	Optional<Instrument> findBySymbol(String symbol);

	boolean existsBySymbol(String symbol);

	List<Instrument> findByActiveTrueOrderById();

	// Fiyatı, okuduğu fiyattan hesaplayan işlemler (adım ve piyasa olayı) satırları kilitleyerek okur: aynı anda
	// gelen ikinci işlem birincinin commit'ini bekler ve onun yazdığı fiyatın üstüne uygulanır, hiçbiri kaybolmaz.
	// order by i.id iki işlemin satırları aynı sırada kilitlemesini sağlar, birbirlerini karşılıklı beklemezler.
	// null verilen süzgeç uygulanmaz.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select i from Instrument i join fetch i.market m
			where i.active = true and (:marketId is null or m.id = :marketId) and (:sectorId is null or i.sector.id = :sectorId)
			order by i.id""")
	List<Instrument> lockActive(Long marketId, Long sectorId);

	// like yerine locate: kullanıcının yazdığı % ve _ joker sayılmaz. Türkçe harfleri translate küçültür, sonuç
	// veritabanının dil ayarına bağlı kalmaz; I, ı, İ ve i aynı harf sayılır (YOLLARI = yollari).
	// EntityGraph piyasa ve sektörü aynı sorguda getirir, yoksa her satır için ayrı sorgu atılırdı.
	@EntityGraph(attributePaths = { "market", "sector" })
	@Query("""
			select i from Instrument i
			where (:market is null or i.market.code = :market)
			  and (:sectorId is null or i.sector.id = :sectorId)
			  and (:includeInactive = true or (i.active = true and i.market.active = true))
			  and (locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(i.symbol, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0
			    or locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(i.name, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0)""")
	Page<Instrument> search(String market, Long sectorId, String q, boolean includeInactive, Pageable pageable);
}
