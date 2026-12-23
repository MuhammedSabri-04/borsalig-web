// P-8.2 – Lig servisi sözleşmesi, P-8.3 – katılma, üye çıkarma, ayrılma, P-8.4 – sıralama, P-8.5 – bitiş
package com.muhammedsabri.service;

import java.util.List;

import com.muhammedsabri.dto.DtoLeague;
import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueRank;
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

	// Davet koduyla, sadece başlamamış lige. Lig portföyü ligin başlangıç bakiyesiyle açılır.
	DtoLeague join(Long userId, DtoLeagueJoinIU request);

	// Sadece OWNER, sadece başlamamış ligde. Üyelik ve lig portföyü silinir, davet kodu yenilenir.
	void removeMember(Long userId, Long leagueId, Long memberUserId);

	// Başlamamış ligde üyelik ve portföy silinir. Süren ligde ikisi de kalır, bekleyen emirler iptal edilir.
	void leave(Long userId, Long leagueId);

	// Toplam değere göre büyükten küçüğe, eşitlikte önce katılan önde. Lig bitene kadar güncel fiyatla, sonra kayıtlı
	// bitiş değerleriyle.
	List<DtoLeagueRank> ranking(Long leagueId);

	// Kazananı ve bitiş değerlerini kaydeder, bekleyen emirleri iptal eder, üyelere bildirim gönderir. Bitmiş ligde
	// hiçbir şey yapmaz, başlamamış lig 422 alır.
	void finish(Long leagueId);
}
