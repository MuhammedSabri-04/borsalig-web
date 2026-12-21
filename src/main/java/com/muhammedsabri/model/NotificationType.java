// P-4.2 – notifications.type sabit değerleri
package com.muhammedsabri.model;

// Değerler V1__schema.sql'deki CHECK listesiyle aynı; veritabanına adıyla (STRING) yazılır.
public enum NotificationType {
	PRICE_ALERT, LEAGUE_FINISHED, ORDER_FILLED, ORDER_REJECTED
}
