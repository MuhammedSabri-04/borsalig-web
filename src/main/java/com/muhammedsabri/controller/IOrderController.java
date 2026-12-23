// P-7.3 – Emir adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.User;

public interface IOrderController {

	RootEntity<DtoOrder> createOrder(DtoOrderIU request, User currentUser);
}
