// P-4.2 – orders.status sabit değerleri
package com.muhammedsabri.model;

// Değerler V1__schema.sql'deki CHECK listesiyle aynı; veritabanına adıyla (STRING) yazılır.
public enum OrderStatus {
	PENDING, FILLED, REJECTED, CANCELLED
}
