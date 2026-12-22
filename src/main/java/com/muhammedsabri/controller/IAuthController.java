// P-5.7 – Kayıt, giriş ve çıkış sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoAuth;
import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoRegisterIU;

public interface IAuthController {

	RootEntity<DtoAuth> register(DtoRegisterIU request);

	RootEntity<DtoAuth> login(DtoLoginIU request);

	RootEntity<Void> logout();
}
