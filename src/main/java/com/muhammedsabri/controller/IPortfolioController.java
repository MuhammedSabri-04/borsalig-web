// P-7.2 – Portföy adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoPortfolio;
import com.muhammedsabri.dto.DtoPortfolioSummary;
import com.muhammedsabri.dto.DtoTrade;
import com.muhammedsabri.model.User;

public interface IPortfolioController {

	RootEntity<List<DtoPortfolioSummary>> list(Long leagueId, User currentUser);

	RootEntity<DtoPortfolio> get(Long id, User currentUser);

	RootEntity<DtoPage<DtoTrade>> trades(Long id, DtoPageIU page, User currentUser);
}
