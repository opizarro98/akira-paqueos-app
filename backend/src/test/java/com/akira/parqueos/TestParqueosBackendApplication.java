package com.akira.parqueos;

import org.springframework.boot.SpringApplication;

public class TestParqueosBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(ParqueosBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
