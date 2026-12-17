package com.muhammedsabri.starter;

import org.springframework.boot.SpringApplication;

public class TestBorsaligWebApplication {

	public static void main(String[] args) {
		SpringApplication.from(BorsaligWebApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
