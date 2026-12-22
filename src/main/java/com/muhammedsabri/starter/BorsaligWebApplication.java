// P-1.1 – Uygulama sınıfı, P-5.4 – varsayılan kullanıcı kapalı
package com.muhammedsabri.starter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

// Uygulama sınıfı "starter" paketinde durduğu için varsayılan tarama sadece o paketi görür.
// scanBasePackages, @ComponentScan("com.muhammedsabri") ile aynı işi yapar ama Boot'un
// TypeExcludeFilter'larını korur (test dilimleri ve @TestConfiguration sınıfları taranmaz).
//
// exclude: yoksa Boot açılışta "user" adlı, şifresi loga yazılan bir kullanıcı üretir. Kullanıcılar veritabanında.
@SpringBootApplication(scanBasePackages = "com.muhammedsabri", exclude = UserDetailsServiceAutoConfiguration.class)
@EntityScan(basePackages = "com.muhammedsabri.model")
@EnableJpaRepositories(basePackages = "com.muhammedsabri.repository")
public class BorsaligWebApplication {

	public static void main(String[] args) {
		SpringApplication.run(BorsaligWebApplication.class, args);
	}

}
