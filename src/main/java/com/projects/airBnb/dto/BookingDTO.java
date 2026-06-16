package com.projects.airBnb.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.projects.airBnb.entities.Hotel;
import com.projects.airBnb.entities.Room;
import com.projects.airBnb.entities.User;
import com.projects.airBnb.entities.enums.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BookingDTO {

    private Long id;
    private Integer roomsCount;
    private LocalDate checkInTime;
    private LocalDate checkOutTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private BookingStatus bookingStatus;
    private BigDecimal amount;
    private Set<GuestDTO> guests;



}
