package com.projects.airBnb.controllers;

import com.projects.airBnb.dto.BookingDTO;
import com.projects.airBnb.dto.BookingRequest;
import com.projects.airBnb.dto.GuestDTO;
import com.projects.airBnb.services.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/bookings")
public class HotelBookingController {

    private final BookingService bookingService;

    @PostMapping("/init")
    public ResponseEntity<BookingDTO> initializeBooking(@RequestBody BookingRequest bookingRequest){
        return ResponseEntity.ok(bookingService.initializeBooking(bookingRequest));
    }

    @PostMapping("/{bookingId}/addGuests")
    public ResponseEntity<BookingDTO> addGuests(@PathVariable Long bookingId,
                                                @RequestBody List<GuestDTO> guests){
        return ResponseEntity.ok(bookingService.addGuests(bookingId,guests));
    }
    @PostMapping("/{bookingId}/payment")
    public ResponseEntity<Map<String,String>> intialisePayment(@PathVariable Long bookingId){
        String sessionUrl =bookingService.intialisePayment(bookingId);
        return ResponseEntity.ok(Map.of("Session URL :",sessionUrl));
    }
    @PostMapping("/{bookingId}/cancel")
    public ResponseEntity<Void> cancelBooking(@PathVariable Long bookingId){
        bookingService.cancelBooking(bookingId);
        return ResponseEntity.noContent().build();
    }



}
