// P-5.6 – Kayıt ve giriş
package com.muhammedsabri.service.impl;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoAuth;
import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoRegisterIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.jwt.JwtService.IssuedToken;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IAuthService;
import com.muhammedsabri.service.IUserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements IAuthService {

	private final IUserService userService;
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	// Rol istekten okunmaz, her kayıt Yatırımcı'dır (FR-AUTH-02). Cevap girişle aynı, ikinci bir giriş gerekmez.
	@Override
	@Transactional
	public DtoAuth register(DtoRegisterIU request) {
		User user = userService.createUser(request.email(), request.password(), request.displayName(),
				RoleName.INVESTOR);
		return authenticated(user);
	}

	// Kontrollerin sırası önemli: hesabın pasif olduğu sadece şifreyi bilene söylenir. Şifre bilinmiyorsa
	// kayıtsız, pasif ve aktif e-postanın cevabı aynıdır (FR-AUTH-06, 07).
	@Override
	@Transactional(readOnly = true)
	public DtoAuth login(DtoLoginIU request) {
		User user = userRepository.findWithRoleByEmail(User.normalizeEmail(request.email()))
				.filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.INVALID_CREDENTIALS, null)));

		if (!user.isActive()) {
			throw new BaseException(new ErrorMessage(MessageType.ACCOUNT_DISABLED, null));
		}
		return authenticated(user);
	}

	private DtoAuth authenticated(User user) {
		IssuedToken issued = jwtService.issue(user);
		return new DtoAuth(issued.token(), issued.expiresAt(), DtoUser.from(user));
	}
}
