// P-10.2 – Kullanıcı yönetimi: arama, ekleme, rol, aktiflik ve silme
package com.muhammedsabri.service.impl;

import java.util.Arrays;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoAdminUser;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserFilterIU;
import com.muhammedsabri.dto.DtoUserRoleIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PriceAlertRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserAdminService;
import com.muhammedsabri.service.IUserService;

import lombok.RequiredArgsConstructor;

// Rol ve aktiflik değişikliği hemen etkilidir: JWT filtresi kullanıcıyı her istekte veritabanından okur (FR-USR-04, 05).
@Service
@RequiredArgsConstructor
public class UserAdminServiceImpl implements IUserAdminService {

	private static final Sort NEWEST_FIRST = Sort.by("id").descending();

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final OrderRepository orderRepository;
	private final PriceAlertRepository priceAlertRepository;
	private final IUserService userService;

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoAdminUser> list(DtoUserFilterIU filter, DtoPageIU page) {
		return DtoPage.from(userRepository.search(filter.q(), filter.role(), page.toPageable(NEWEST_FIRST)),
				DtoAdminUser::from);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoAdminUser get(Long userId) {
		return DtoAdminUser.from(find(userId));
	}

	// Kayıtla aynı yoldan geçer: 409 kontrolü, şifre hash'i ve kişisel portföy oradadır.
	@Override
	@Transactional
	public DtoAdminUser create(DtoUserCreateIU request) {
		RoleName role = roleName(request.role());
		return DtoAdminUser
				.from(userService.createUser(request.email(), request.password(), request.displayName(), role));
	}

	@Override
	@Transactional
	public DtoAdminUser changeRole(Long currentUserId, Long userId, DtoUserRoleIU request) {
		User user = lockAdminsAndFind(currentUserId, userId);
		RoleName role = roleName(request.role());
		if (role != RoleName.ADMIN) {
			requireAnotherAdmin(user);
		}
		user.setRole(roleRepository.findByName(role).orElseThrow(UserAdminServiceImpl::roleNotFound));
		return DtoAdminUser.from(user);
	}

	@Override
	@Transactional
	public DtoAdminUser setActive(Long currentUserId, Long userId, DtoUserActiveIU request) {
		User user = lockAdminsAndFind(currentUserId, userId);
		if (!request.active()) {
			requireAnotherAdmin(user);
		}
		user.setActive(request.active());
		return DtoAdminUser.from(user);
	}

	// Portföyü, izleme listelerini ve bildirimlerini veritabanı kullanıcıyla birlikte siler.
	@Override
	@Transactional
	public void delete(Long currentUserId, Long userId) {
		User user = lockAdminsAndFind(currentUserId, userId);
		requireAnotherAdmin(user);
		// Veritabanı sadece gerçekleşmiş işlemi korur, reddedilmiş emri kullanıcıyla birlikte silerdi.
		if (orderRepository.existsByPortfolioUserId(userId)) {
			throw hasHistory();
		}
		// Alarmlar kullanıcıdan önce: fiyat adımı da önce alarmı, sonra (bildirim için) kullanıcıyı kilitler. Sıra ters
		// olsaydı ikisi birbirini bekler, veritabanı birini iptal ederdi.
		priceAlertRepository.deleteByUserId(userId);
		try {
			userRepository.delete(user);
			// Flush: DELETE hemen gider. Yoksa lig ve duyuru kısıtının hatası bu catch'in dışında, commit'te çıkardı.
			userRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw hasHistory();
		}
	}

	// Admin sayısını etkileyen işlemler ADMIN rol satırında sıraya girer ve kullanıcıyı kilitten SONRA okur. Kilit
	// olmasa birbirini aynı anda pasifleştiren iki Admin'in ikisi de "diğeri var" sanırdı (FR-USR-06, S16).
	private User lockAdminsAndFind(Long currentUserId, Long userId) {
		if (userId.equals(currentUserId)) {
			throw businessRule("Kendi hesabınızda bu işlemi yapamazsınız");
		}
		roleRepository.findByNameForUpdate(RoleName.ADMIN);
		return find(userId);
	}

	private void requireAnotherAdmin(User user) {
		boolean activeAdmin = user.isActive() && user.getRole().getName() == RoleName.ADMIN;
		if (activeAdmin && userRepository.countByRoleNameAndActiveTrue(RoleName.ADMIN) <= 1) {
			throw businessRule("Sistemde en az bir aktif Admin kalmalı");
		}
	}

	private User find(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Kullanıcı bulunamadı")));
	}

	private static RoleName roleName(String name) {
		return Arrays.stream(RoleName.values()).filter(role -> role.name().equals(name)).findFirst()
				.orElseThrow(UserAdminServiceImpl::roleNotFound);
	}

	private static BaseException roleNotFound() {
		return new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Rol bulunamadı"));
	}

	private static BaseException hasHistory() {
		return businessRule("Emri, lig üyeliği veya duyurusu olan kullanıcı silinemez, pasifleştirebilirsiniz");
	}

	private static BaseException businessRule(String message) {
		return new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, message));
	}
}
