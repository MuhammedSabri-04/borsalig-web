// P-8.2 – Ligde işlem yapılabilen piyasa (FR-LGE-11)
package com.muhammedsabri.dto;

import com.muhammedsabri.model.Market;

public record DtoLeagueMarket(String code, String name) {

	public static DtoLeagueMarket from(Market market) {
		return new DtoLeagueMarket(market.getCode(), market.getName());
	}
}
