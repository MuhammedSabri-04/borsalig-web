// P-6.3 – Simülatörün bir adımdaki yeni fiyatı
package com.muhammedsabri.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;

// Random dışarıdan gelir: uygulama rastgele, test sabit seed verir. Aynı seed aynı fiyat dizisini üretir (FR-SIM-04).
public class PriceGenerator {

	// Fiyatın alt sınırı (FR-SIM-03). Piyasa olayı da bu sınırı kullanır (PriceServiceImpl).
	public static final BigDecimal MIN_PRICE = new BigDecimal("0.0001");

	// Adımların çoğu ±%0,1 civarında, hiçbiri ±%2'den büyük değil (FR-SIM-02). −%2 ile +%2 arası eşit olasılıklı
	// olsaydı binlerce adım sonunda fiyat bir günde üçte birine inerdi.
	private static final double TYPICAL_CHANGE = 0.001;
	private static final double MAX_CHANGE = 0.02;

	private final Random random;

	public PriceGenerator(Random random) {
		this.random = random;
	}

	public BigDecimal next(BigDecimal price) {
		double rate = Math.clamp(random.nextGaussian() * TYPICAL_CHANGE, -MAX_CHANGE, MAX_CHANGE);
		// Sıfıra doğru yuvarlanır: HALF_UP küçük fiyatlarda %2 sınırını aşardı (0,0040 → 0,0041 = %2,5).
		BigDecimal change = price.multiply(BigDecimal.valueOf(rate)).setScale(4, RoundingMode.DOWN);
		return price.add(change).max(MIN_PRICE);
	}
}
