package com.muhammedsabri.starter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

// Uygulama sınıfı "starter" paketinde durduğu için varsayılan tarama sadece o paketi görür.
// scanBasePackages, @ComponentScan("com.muhammedsabri") ile aynı işi yapar ama Boot'un
// TypeExcludeFilter'larını korur (test dilimleri ve @TestConfiguration sınıfları taranmaz).
@SpringBootApplication(scanBasePackages = "com.muhammedsabri")
@EntityScan(basePackages = "com.muhammedsabri.model")
@EnableJpaRepositories(basePackages = "com.muhammedsabri.repository")
public class BorsaligWebApplication {

	public static void main(String[] args) {
		SpringApplication.run(BorsaligWebApplication.class, args);
	}

}
