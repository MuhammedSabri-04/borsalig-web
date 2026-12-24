// P-10.4 – Piyasanın bugünkü işlem hacmi
package com.muhammedsabri.dto;

import java.math.BigDecimal;

public record DtoMarketVolume(String marketCode, BigDecimal volume) {
}
