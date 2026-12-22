// P-5.6 – Kullanıcı servisi sözleşmesi
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;

public interface IUserService {

	// Kullanıcı oluşturan tek yer: kayıt, ci test kullanıcıları ve Faz 8'deki "Admin kullanıcı ekler" bunu çağırır.
	User createUser(String email, String rawPassword, String displayName, RoleName role);

	DtoUser getMe(Long userId);

	DtoUser updateProfile(Long userId, DtoProfileIU request);

	void changePassword(Long userId, DtoPasswordIU request);
}
