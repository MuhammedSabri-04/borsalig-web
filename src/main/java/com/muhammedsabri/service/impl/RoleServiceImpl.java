// P-10.3 – Rollerin yetki listesini okuma ve değiştirme
package com.muhammedsabri.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoPermission;
import com.muhammedsabri.dto.DtoRole;
import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PermissionRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.service.IRoleService;

import lombok.RequiredArgsConstructor;

// Yetkiler token'da değil veritabanındadır ve her istekte okunur: değişiklik, açık oturumların bir sonraki isteğinde
// kendiliğinden geçerli olur (FR-ROLE-04).
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements IRoleService {

	private static final String ROLE_MANAGE = "ROLE_MANAGE";

	private final RoleRepository roleRepository;
	private final PermissionRepository permissionRepository;

	@Override
	@Transactional(readOnly = true)
	public List<DtoRole> listRoles() {
		return roleRepository.findAllByOrderById().stream().map(DtoRole::from).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoPermission> listPermissions() {
		return permissionRepository.findAllByOrderById().stream().map(DtoPermission::from).toList();
	}

	// Rol satırı kilitlenir, rolün yetkileri ondan SONRA okunur: aynı anda gelen iki kayıttan ikincisi birincinin
	// yazdığı listeyi görür. Kilit olmasa aynı yetkiyi ikisi de eklemeye çalışır, ikincisi 500 alırdı.
	@Override
	@Transactional
	public DtoRole updatePermissions(Long roleId, DtoRolePermissionsIU request) {
		Role role = roleRepository.findByIdForUpdate(roleId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Rol bulunamadı")));
		Set<Permission> requested = findPermissions(request.permissions());
		// Yoksa rol yönetimine kimse giremez, yetkiyi geri verecek kimse de kalmazdı (FR-ROLE-05).
		if (role.getName() == RoleName.ADMIN && !request.permissions().contains(ROLE_MANAGE)) {
			throw new BaseException(
					new ErrorMessage(MessageType.BUSINESS_RULE, "Admin rolünden ROLE_MANAGE yetkisi çıkarılamaz"));
		}
		role.getPermissions().retainAll(requested);
		role.getPermissions().addAll(requested);
		return DtoRole.from(role);
	}

	// Kodlar sorguya gönderilmez, okunan 22 yetkiyle burada eşleştirilir: listede ne yazarsa yazsın veritabanına gitmez.
	private Set<Permission> findPermissions(List<String> codes) {
		Map<String, Permission> byCode = permissionRepository.findAllByOrderById().stream()
				.collect(Collectors.toMap(Permission::getCode, Function.identity()));
		Set<Permission> permissions = new HashSet<>();
		for (String code : codes) {
			Permission permission = byCode.get(code);
			if (permission == null) {
				throw new FieldValidationException("permissions", "Listede bilinmeyen yetki kodu var");
			}
			permissions.add(permission);
		}
		return permissions;
	}
}
