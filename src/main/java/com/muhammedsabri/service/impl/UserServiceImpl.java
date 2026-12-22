// P-5.6 – Kullanıcı oluşturma, profil ve şifre
package com.muhammedsabri.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements IUserService {

	// Kişisel portföyün başlangıç nakdi (FR-PRT-01, S12).
	private static final BigDecimal PERSONAL_BALANCE = new BigDecimal("100000.00");

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PortfolioRepository portfolioRepository;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	// Tek transaction: portföy açılamazsa kullanıcı da oluşmaz, portföysüz kullanıcı kalmaz.
	@Override
	@Transactional
	public User createUser(String email, String rawPassword, String displayName, RoleName role) {
		String normalizedEmail = User.normalizeEmail(email);
		if (userRepository.existsByEmail(normalizedEmail)) {
			throw emailTaken();
		}
		Role userRole = roleRepository.findByName(role)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Rol bulunamadı: " + role)));

		User user = new User();
		user.setEmail(normalizedEmail);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setDisplayName(displayName.strip());
		user.setRole(userRole);
		user.setCreatedAt(LocalDateTime.now(clock));

		try {
			// Flush: INSERT hemen gider. save() yetseydi unique ihlali commit'te, bu catch'in dışında çıkardı.
			userRepository.saveAndFlush(user);
		} catch (DataIntegrityViolationException e) {
			// Aynı anda gelen iki kayıt yukarıdaki kontrolü birlikte geçebilir, ikincisini uk_users_email durdurur.
			throw emailTaken();
		}

		portfolioRepository.save(personalPortfolio(user));
		return user;
	}

	@Override
	@Transactional(readOnly = true)
	public DtoUser getMe(Long userId) {
		return DtoUser.from(findUser(userId));
	}

	@Override
	@Transactional
	public DtoUser updateProfile(Long userId, DtoProfileIU request) {
		User user = findUser(userId);
		// save() gerekmez: transaction içinde okunan entity'deki değişikliği Hibernate commit'te yazar.
		user.setDisplayName(request.displayName().strip());
		return DtoUser.from(user);
	}

	@Override
	@Transactional
	public void changePassword(Long userId, DtoPasswordIU request) {
		User user = findUser(userId);
		if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
			// 401 değil 422: 401 mobilde oturumu kapatır, kullanıcı ise sadece şifresini yanlış yazdı (FR-AUTH-14).
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, "Eski şifre yanlış"));
		}
		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
	}

	private User findUser(Long userId) {
		return userRepository.findWithRoleById(userId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Kullanıcı bulunamadı")));
	}

	private Portfolio personalPortfolio(User user) {
		Portfolio portfolio = new Portfolio();
		portfolio.setUser(user);
		portfolio.setCashBalance(PERSONAL_BALANCE);
		portfolio.setStartingBalance(PERSONAL_BALANCE);
		return portfolio;
	}

	private BaseException emailTaken() {
		return new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu e-posta kayıtlı"));
	}
}
