// P-4.3 – Order repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {
}
