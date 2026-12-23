// P-8.2 – Lig adresleri sözleşmesi, P-8.3 – katılma, üye çıkarma, ayrılma, P-8.4 – sıralama
package com.muhammedsabri.controller;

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
import com.muhammedsabri.model.User;

public interface ILeagueController {

	RootEntity<DtoPage<DtoLeagueSummary>> list(DtoLeagueQueryIU query, DtoPageIU page, User currentUser);

	RootEntity<DtoLeague> get(Long id, User currentUser);

	RootEntity<DtoLeague> create(DtoLeagueCreateIU request, User currentUser);

	RootEntity<DtoLeague> update(Long id, DtoLeagueUpdateIU request, User currentUser);

	RootEntity<Void> delete(Long id, User currentUser);

	RootEntity<DtoLeague> join(DtoLeagueJoinIU request, User currentUser);

	RootEntity<Void> removeMember(Long id, Long userId, User currentUser);

	RootEntity<Void> leave(Long id, User currentUser);

	RootEntity<List<DtoLeagueRank>> ranking(Long id);
}
