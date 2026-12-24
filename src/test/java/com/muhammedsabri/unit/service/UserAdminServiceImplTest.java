// P-10.5 – Kullanıcı yönetimi kuralları: son Admin, kendi hesabı, rol eşleşmesi ve silme
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.muhammedsabri.dto.DtoAdminUser;
import com.muhammedsabri.dto.DtoUserActiveIU;
import com.muhammedsabri.dto.DtoUserCreateIU;
import com.muhammedsabri.dto.DtoUserRoleIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PriceAlertRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserService;
import com.muhammedsabri.service.impl.UserAdminServiceImpl;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceImplTest {

	private static final Long ME = 1L;
	private static final Long OTHER = 2L;
	private static final String SELF = "Kendi hesabınızda bu işlemi yapamazsınız";
	private static final String LAST_ADMIN = "Sistemde en az bir aktif Admin kalmalı";
	private static final String HISTORY = "Emri, lig üyeliği veya duyurusu olan kullanıcı silinemez, pasifleştirebilirsiniz";

	@Mock
	private UserRepository userRepository;
	@Mock
	private RoleRepository roleRepository;
	@Mock
	private OrderRepository orderRepository;
	@Mock
	private PriceAlertRepository priceAlertRepository;
	@Mock
	private IUserService userService;

	@InjectMocks
	private UserAdminServiceImpl service;

	private final User other = user(RoleName.ADMIN);

	@BeforeEach
	void setUp() {
		lenient().when(userRepository.findById(OTHER)).thenReturn(Optional.of(other));
		for (RoleName name : RoleName.values()) {
			lenient().when(roleRepository.findByName(name)).thenReturn(Optional.of(role(name)));
		}
	}

	// ---- Kendi hesabı ve son Admin ----

	@Test
	@DisplayName("FR-USR-06 / FR-USR-07 kendi rolü, aktifliği ve silinmesi BUSINESS_RULE, hiçbir şey okunmaz")
	void kendiHesabi() {
		for (ThrowingCallable action : adminLosers(ME)) {
			assertError(action, MessageType.BUSINESS_RULE, SELF);
		}
		verifyNoInteractions(userRepository, roleRepository, orderRepository);
	}

	@Test
	@DisplayName("FR-USR-06 / S16 tek aktif Admin'in rolü değişmez, pasifleşmez ve silinmez")
	void sonAdmin() {
		activeAdmins(1);

		for (ThrowingCallable action : adminLosers(OTHER)) {
			assertError(action, MessageType.BUSINESS_RULE, LAST_ADMIN);
		}
		assertThat(other.getRole().getName()).isEqualTo(RoleName.ADMIN);
		assertThat(other.isActive()).isTrue();
		verify(userRepository, never()).delete(any());
	}

	@Test
	@DisplayName("FR-USR-06 iki aktif Admin varken diğer Admin pasifleştirilir")
	void ikiAdmin() {
		activeAdmins(2);

		assertThat(service.setActive(ME, OTHER, new DtoUserActiveIU(false)).active()).isFalse();
		assertThat(other.isActive()).isFalse();
	}

	@Test
	@DisplayName("FR-USR-06 Admin sayısını azaltmayan işlemler tek Admin varken de yapılır")
	void adminSayisiniAzaltmayanlar() {
		activeAdmins(1);

		assertThat(service.changeRole(ME, OTHER, new DtoUserRoleIU("ADMIN")).role()).isEqualTo(RoleName.ADMIN);
		assertThat(service.setActive(ME, OTHER, new DtoUserActiveIU(true)).active()).isTrue();

		// Zaten pasif olan Admin silinince aktif Admin sayısı değişmez.
		other.setActive(false);
		service.delete(ME, OTHER);
		verify(userRepository).delete(other);
	}

	@Test
	@DisplayName("FR-USR-06 ADMIN rol satırı, kullanıcı okunmadan ve Admin'ler sayılmadan önce kilitlenir")
	void onceKilit() {
		activeAdmins(2);

		service.setActive(ME, OTHER, new DtoUserActiveIU(false));

		InOrder order = inOrder(roleRepository, userRepository);
		order.verify(roleRepository).findByNameForUpdate(RoleName.ADMIN);
		order.verify(userRepository).findById(OTHER);
		order.verify(userRepository).countByRoleNameAndActiveTrue(RoleName.ADMIN);
	}

	// ---- Ekleme ve rol ----

	@Test
	@DisplayName("FR-USR-03 kullanıcı istenen rolle, kayıtla aynı servisten oluşturulur")
	void ekleme() {
		User created = user(RoleName.MARKET_MANAGER);
		when(userService.createUser("a@x.com", "dogru-sifre", "Ayşe", RoleName.MARKET_MANAGER)).thenReturn(created);

		DtoAdminUser response = service.create(new DtoUserCreateIU("a@x.com", "dogru-sifre", "Ayşe", "MARKET_MANAGER"));

		assertThat(response).isEqualTo(new DtoAdminUser(OTHER, "a@x.com", "Ayşe", RoleName.MARKET_MANAGER, true,
				LocalDateTime.of(2026, 12, 21, 10, 0)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "viewer", "ROOT" })
	@DisplayName("FR-USR-03 / FR-USR-04 olmayan rol NO_RECORD_EXIST, kullanıcı oluşmaz ve rolü değişmez")
	void olmayanRol(String role) {
		assertError(() -> service.create(new DtoUserCreateIU("a@x.com", "dogru-sifre", "Ayşe", role)),
				MessageType.NO_RECORD_EXIST, "Rol bulunamadı");
		assertError(() -> service.changeRole(ME, OTHER, new DtoUserRoleIU(role)), MessageType.NO_RECORD_EXIST,
				"Rol bulunamadı");

		verifyNoInteractions(userService);
		assertThat(other.getRole().getName()).isEqualTo(RoleName.ADMIN);
	}

	@Test
	@DisplayName("FR-USR-02 / FR-USR-04 / FR-USR-05 / FR-USR-07 olmayan kullanıcı NO_RECORD_EXIST")
	void olmayanKullanici() {
		assertError(() -> service.get(99L), MessageType.NO_RECORD_EXIST, "Kullanıcı bulunamadı");
		for (ThrowingCallable action : adminLosers(99L)) {
			assertError(action, MessageType.NO_RECORD_EXIST, "Kullanıcı bulunamadı");
		}
	}

	// ---- Silme ----

	@Test
	@DisplayName("FR-USR-07 emri olan kullanıcı BUSINESS_RULE, silme hiç denenmez")
	void emriOlan() {
		other.setRole(role(RoleName.INVESTOR));
		when(orderRepository.existsByPortfolioUserId(OTHER)).thenReturn(true);

		assertError(() -> service.delete(ME, OTHER), MessageType.BUSINESS_RULE, HISTORY);

		verify(userRepository, never()).delete(any());
	}

	@Test
	@DisplayName("FR-USR-07 veritabanının reddi (lig üyeliği, duyuru) de BUSINESS_RULE olur")
	void veritabaniReddi() {
		other.setRole(role(RoleName.INVESTOR));
		doThrow(new DataIntegrityViolationException("fk")).when(userRepository).flush();

		assertError(() -> service.delete(ME, OTHER), MessageType.BUSINESS_RULE, HISTORY);
	}

	// ---- Yardımcılar ----

	// Bir Admin'i Admin olmaktan çıkaran üç işlem.
	private List<ThrowingCallable> adminLosers(Long userId) {
		return List.of(() -> service.changeRole(ME, userId, new DtoUserRoleIU("VIEWER")),
				() -> service.setActive(ME, userId, new DtoUserActiveIU(false)), () -> service.delete(ME, userId));
	}

	private void activeAdmins(long count) {
		lenient().when(userRepository.countByRoleNameAndActiveTrue(RoleName.ADMIN)).thenReturn(count);
	}

	private static void assertError(ThrowingCallable action, MessageType type, String message) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BaseException.class, e -> {
			assertThat(e.getMessageType()).isEqualTo(type);
			assertThat(e).hasMessageContaining(message);
		});
	}

	private static User user(RoleName role) {
		User user = new User();
		user.setId(OTHER);
		user.setEmail("a@x.com");
		user.setDisplayName("Ayşe");
		user.setRole(role(role));
		user.setCreatedAt(LocalDateTime.of(2026, 12, 21, 10, 0, 0, 987_654_321));
		return user;
	}

	private static Role role(RoleName name) {
		Role role = new Role();
		role.setName(name);
		return role;
	}
}
