package com.projects.airBnb.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.projects.airBnb.entities.User;
import com.projects.airBnb.entities.enums.Gender;
import jakarta.persistence.*;
import lombok.Data;

@Data
public class GuestDTO {
    private Long id;
    @JsonIgnore
    private User user;
    private String name;
    private Gender gender;
    private Integer age;
}
