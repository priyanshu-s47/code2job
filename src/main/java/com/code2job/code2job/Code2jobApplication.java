package com.code2job.code2job;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class Code2jobApplication {

	public static void main(String[] args) {
		SpringApplication.run(Code2jobApplication.class, args);
	}

}
