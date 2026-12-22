// P-2.2 – Health ve info açık, P-5.4 – tek JWT zinciri
package com.muhammedsabri.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.muhammedsabri.handler.SecurityErrorHandler;
import com.muhammedsabri.jwt.JwtAuthenticationFilter;
import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.repository.UserRepository;

import lombok.RequiredArgsConstructor;

// Zincir sadece "giriş yapılmış mı?" sorusuna bakar. "Yetkisi var mı?" sorusunu her endpoint kendisi sorar:
// @PreAuthorize("hasAuthority('KOD')"). @EnableMethodSecurity olmazsa bu anotasyonlar sessizce yok sayılır.
// Burada rol adıyla kural YOK (NFR-SEC-08): olsaydı admin yetki eşlemesini değiştirdiğinde etkisi olmazdı.
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

	private final JwtService jwtService;
	private final UserRepository userRepository;
	private final SecurityErrorHandler securityErrorHandler;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				// Sıra önemli: ilk eşleşen kural geçerlidir.
				.authorizeHttpRequests(auth -> auth
						// Pipeline deploy'dan sonra bu iki adresi giriş yapmadan okur
						.requestMatchers("/actuator/health", "/actuator/info").permitAll()
						.requestMatchers("/actuator/**").authenticated()
						// /auth/** toptan açılmaz: logout token ister (FR-AUTH-15)
						.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
						.requestMatchers("/api/**").authenticated()
						// React'in statik dosyaları ve Swagger. Veri buradan değil /api'den gelir
						.anyRequest().permitAll())
				// CSRF çerezle gelen oturumlara karşıdır. Token'ı tarayıcı kendiliğinden göndermez, istemci başlığa yazar
				.csrf(AbstractHttpConfigurer::disable)
				// Sunucu oturum tutmaz, her istek kendi token'ıyla tanınır
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// Spring'in kendi /logout adresi kapalı, çıkış /api/v1/auth/logout'ta
				.logout(AbstractHttpConfigurer::disable)
				// 401 ve 403, ApiError gövdesiyle döner (NFR-API-02)
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(securityErrorHandler)
						.accessDeniedHandler(securityErrorHandler))
				// Kimlik, adres kurallarından önce belirlenmiş olmalı
				.addFilterBefore(new JwtAuthenticationFilter(jwtService, userRepository),
						UsernamePasswordAuthenticationFilter.class)
				.build();
	}

}
