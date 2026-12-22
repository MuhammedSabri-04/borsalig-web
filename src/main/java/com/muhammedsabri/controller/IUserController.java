// P-5.7 – Kullanıcının kendi hesabı sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.model.User;

// currentUser istekten değil token'dan gelir: kimse başkasının id'sini yazıp onun hesabına ulaşamaz.
public interface IUserController {

	RootEntity<DtoUser> getMe(User currentUser);

	RootEntity<DtoUser> updateMe(User currentUser, DtoProfileIU request);

	RootEntity<Void> changePassword(User currentUser, DtoPasswordIU request);
}
