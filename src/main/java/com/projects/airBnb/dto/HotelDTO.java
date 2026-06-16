package com.projects.airBnb.dto;

import com.projects.airBnb.entities.HotelContactInfo;
import lombok.Data;

@Data
public class HotelDTO {

    private Long id;
    private String name;
    private String city;
    private String[] photos;
    private String[] amenities;
    private HotelContactInfo contactInfo;
    private boolean active;

}
