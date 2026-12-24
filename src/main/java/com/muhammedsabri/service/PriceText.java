// P-9.2 – Bildirim metinlerinde fiyatın yazılışı
package com.muhammedsabri.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class PriceText {

	private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

	private PriceText() {
	}

	// 1234.5000 → "1.234,50". Dil açıkça verilir: sunucunun dili İngilizce olsa da nokta ve virgül yer değiştirmez.
	// DecimalFormat aynı anda iki işlemde kullanılamaz, bu yüzden sabit olarak saklanmaz.
	public static String format(BigDecimal price) {
		return new DecimalFormat("#,##0.00##", DecimalFormatSymbols.getInstance(TURKISH)).format(price);
	}
}
