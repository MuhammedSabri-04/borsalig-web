// P-10.5 – Rolün yetki listesini değiştirme kuralları
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.dto.DtoRole;
import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PermissionRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.service.impl.RoleServiceImpl;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

	private static final Long ADMIN = 1L;
	private static final Long INVESTOR = 3L;

	@Mock
	private RoleRepository roleRepository;
	@Mock
	private PermissionRepository permissionRepository;

	@InjectMocks
	private RoleServiceImpl service;

	private final Permission order = permission("ORDER_CREATE");
	private final Permission league = permission("LEAGUE_READ");
	private final Permission report = permission("REPORT_READ");
	private final Permission manage = permission("ROLE_MANAGE");
	private final Role admin = role(ADMIN, RoleName.ADMIN, manage, report);
	private final Role investor = role(INVESTOR, RoleName.INVESTOR, order, league);

	@BeforeEach
	void setUp() {
		lenient().when(permissionRepository.findAllByOrderById()).thenReturn(List.of(order, league, report, manage));
		lenient().when(roleRepository.findByIdForUpdate(ADMIN)).thenReturn(Optional.of(admin));
		lenient().when(roleRepository.findByIdForUpdate(INVESTOR)).thenReturn(Optional.of(investor));
	}

	@Test
	@DisplayName("FR-ROLE-03 gönderilen liste rolün yeni listesi olur: ORDER_CREATE çıkar, REPORT_READ eklenir")
	void listeDegisir() {
		DtoRole updated = update(INVESTOR, "REPORT_READ", "LEAGUE_READ");

		assertThat(updated).isEqualTo(new DtoRole(INVESTOR, RoleName.INVESTOR, List.of("LEAGUE_READ", "REPORT_READ")));
		assertThat(investor.getPermissions()).containsExactlyInAnyOrder(league, report);
	}

	@Test
	@DisplayName("FR-ROLE-03 aynı istek ikinci kez aynı sonucu verir, tekrar eden kod bir sayılır, boş liste geçerlidir")
	void tekrarVeBosListe() {
		for (int i = 0; i < 2; i++) {
			assertThat(update(INVESTOR, "LEAGUE_READ", "LEAGUE_READ").permissions()).containsExactly("LEAGUE_READ");
		}
		assertThat(update(INVESTOR).permissions()).isEmpty();
	}

	@Test
	@DisplayName("FR-ROLE-03 bilinmeyen kod permissions alan hatası verir ve rol değişmez, olmayan rol NO_RECORD_EXIST")
	void bilinmeyenKodVeRol() {
		for (String unknown : List.of("ORDER_DELETE", "report_read", "")) {
			assertThatThrownBy(() -> update(INVESTOR, "REPORT_READ", unknown)).isInstanceOfSatisfying(
					FieldValidationException.class, e -> assertThat(e.getField()).isEqualTo("permissions"));
		}
		assertThat(investor.getPermissions()).containsExactlyInAnyOrder(order, league);

		assertThatThrownBy(() -> update(99L, "REPORT_READ")).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));
	}

	@Test
	@DisplayName("FR-ROLE-05 Admin rolünden ROLE_MANAGE çıkarılamaz, diğer kodları değişebilir")
	void adminRolu() {
		assertThatThrownBy(() -> update(ADMIN, "REPORT_READ")).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.BUSINESS_RULE));
		assertThat(admin.getPermissions()).containsExactlyInAnyOrder(manage, report);

		assertThat(update(ADMIN, "ROLE_MANAGE").permissions()).containsExactly("ROLE_MANAGE");
	}

	private DtoRole update(Long roleId, String... codes) {
		return service.updatePermissions(roleId, new DtoRolePermissionsIU(Arrays.asList(codes)));
	}

	private static Role role(Long id, RoleName name, Permission... permissions) {
		Role role = new Role();
		role.setId(id);
		role.setName(name);
		role.getPermissions().addAll(List.of(permissions));
		return role;
	}

	private static Permission permission(String code) {
		Permission permission = new Permission();
		permission.setCode(code);
		return permission;
	}
}
