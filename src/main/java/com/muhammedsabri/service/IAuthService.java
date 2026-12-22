// P-5.6 – Kayıt ve giriş servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoAuth;
import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoRegisterIU;

public interface IAuthService {

	DtoAuth register(DtoRegisterIU request);

	DtoAuth login(DtoLoginIU request);
}
