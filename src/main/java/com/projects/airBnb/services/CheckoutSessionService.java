package com.projects.airBnb.services;

import com.projects.airBnb.entities.Booking;

public interface CheckoutSessionService {

    String getCheckOutSession(Booking booking, String successUrl, String failureUrl);

}
