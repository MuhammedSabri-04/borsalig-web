package com.muhammedsabri.borsalig_web;

import org.springframework.boot.SpringApplication;

import com.muhammedsabri.starter.BorsaligWebApplication;

public class TestBorsaligWebApplication {

	public static void main(String[] args) {
		SpringApplication.from(BorsaligWebApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
