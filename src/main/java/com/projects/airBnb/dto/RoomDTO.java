package com.projects.airBnb.dto;

import com.projects.airBnb.entities.Hotel;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class RoomDTO {

    private Long id;
    private String type;
    private BigDecimal basePrice;
    private String[] photos;
    private String[] amenities;
    private Integer totalCount;
    private Integer capacity;

}
