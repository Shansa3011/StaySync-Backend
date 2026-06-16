package com.projects.airBnb.dto;

import lombok.Data;

@Data
public class SignUpRequestDTO {

    private String email,password;
    private String name;

}
