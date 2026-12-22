// P-6.2 – Piyasa adresleri sözleşmesi
package com.muhammedsabri.controller;

import java.util.List;

import com.muhammedsabri.dto.DtoMarket;
import com.muhammedsabri.dto.DtoMarketIU;
import com.muhammedsabri.model.User;

public interface IMarketController {

	RootEntity<List<DtoMarket>> list(User currentUser);

	RootEntity<DtoMarket> create(DtoMarketIU request);

	RootEntity<DtoMarket> update(Long id, DtoMarketIU request);

	RootEntity<Void> delete(Long id);
}
