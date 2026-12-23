// P-8.2 – Lig servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoLeague;
import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueSummary;
import com.muhammedsabri.dto.DtoLeagueUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;

public interface ILeagueService {

	// Kuran kişi OWNER üye olur ve lig portföyü açılır.
	DtoLeague create(Long userId, DtoLeagueCreateIU request);

	// Kullanıcının ligleri (mine) veya bütün ligler (all), yeniden eskiye.
	DtoPage<DtoLeagueSummary> list(Long userId, DtoLeagueQueryIU query, DtoPageIU page);

	DtoLeague get(Long userId, Long leagueId);

	// Düzenleme ve silme: sadece OWNER (403), sadece başlamamış ligde (422).
	DtoLeague update(Long userId, Long leagueId, DtoLeagueUpdateIU request);

	void delete(Long userId, Long leagueId);
}
