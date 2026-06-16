package com.projects.airBnb.services;

import com.projects.airBnb.dto.BookingDTO;
import com.projects.airBnb.dto.BookingRequest;
import com.projects.airBnb.dto.GuestDTO;
import com.stripe.model.Event;

import java.util.List;

public interface BookingService {
    BookingDTO initializeBooking(BookingRequest bookingRequest);

    BookingDTO addGuests(Long bookingId,List<GuestDTO> guests);

    String intialisePayment(Long bookingId);

    void capturePayment(Event event);

    void cancelBooking(Long bookingId);
}
