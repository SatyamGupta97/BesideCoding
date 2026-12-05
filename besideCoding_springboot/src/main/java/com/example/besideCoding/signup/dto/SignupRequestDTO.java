package com.example.besideCoding.signup.dto;

import lombok.Data;

/** Only the fields a visitor may choose; everything else on {@code Users} is server controlled. */
@Data
public class SignupRequestDTO {
    private String name;
    private String email;
    private String password;
}
