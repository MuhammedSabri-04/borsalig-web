// P-7.2 – Portföy servisi sözleşmesi, P-8.1 – toplam değer
package com.muhammedsabri.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPortfolio;
import com.muhammedsabri.dto.DtoPortfolioSummary;
import com.muhammedsabri.dto.DtoTrade;
import com.muhammedsabri.model.Portfolio;

public interface IPortfolioService {

	// Portföy yoksa 404, başkasınınsa 403. Sahiplik kuralı sadece burada yazılır, emir servisi de bunu çağırır (INV-07).
	Portfolio findOwned(Long portfolioId, Long userId);

	// leagueId null ise bütün portföyler.
	List<DtoPortfolioSummary> list(Long userId, Long leagueId);

	DtoPortfolio get(Long userId, Long portfolioId);

	DtoPage<DtoTrade> trades(Long userId, Long portfolioId, DtoPageIU page);

	// Portföy id'si → bloke dahil nakit + pozisyonların güncel değeri. Portföy listesi ve lig sıralaması aynı hesabı
	// kullanır, bu yüzden iki ekranda aynı sayı görünür (INV-03, INV-05).
	Map<Long, BigDecimal> totalValues(Collection<Portfolio> portfolios);
}
