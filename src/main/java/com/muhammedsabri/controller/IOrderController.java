// P-7.3 – Emir adresleri sözleşmesi, P-7.4 – liste ve iptal
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.dto.DtoOrderQueryIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;

public interface IOrderController {

	RootEntity<DtoOrder> createOrder(DtoOrderIU request, User currentUser);

	RootEntity<DtoPage<DtoOrder>> list(DtoOrderQueryIU query, DtoPageIU page, User currentUser);

	RootEntity<DtoOrder> cancel(Long id, User currentUser);
}
