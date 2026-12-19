package edu.ddd.cp;

import org.springframework.boot.SpringApplication;

public class TestCpApplication {

	public static void main(String[] args) {
		SpringApplication.from(CpApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
