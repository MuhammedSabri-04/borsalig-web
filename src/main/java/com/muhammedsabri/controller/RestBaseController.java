package com.muhammedsabri.controller;

// Bütün controller impl sınıfları bunu extend eder: return ok(service.getX());
public abstract class RestBaseController {

	public <T> RootEntity<T> ok(T data) {

		return RootEntity.ok(data);
	}
}
