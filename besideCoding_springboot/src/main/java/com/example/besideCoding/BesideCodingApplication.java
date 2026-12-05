package com.example.besideCoding;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BesideCodingApplication {

	public static void main(String[] args) {
		// Contest windows are stored without a zone; the server and the client both treat them as UTC.
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		SpringApplication.run(BesideCodingApplication.class, args);
	}

}
