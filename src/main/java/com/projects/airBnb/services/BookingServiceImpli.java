package com.projects.airBnb.services;

import com.projects.airBnb.dto.BookingDTO;
import com.projects.airBnb.dto.BookingRequest;
import com.projects.airBnb.dto.GuestDTO;
import com.projects.airBnb.entities.*;
import com.projects.airBnb.entities.enums.BookingStatus;
import com.projects.airBnb.exceptions.ResourceNotFoundException;
import com.projects.airBnb.exceptions.UnauthorizedException;
import com.projects.airBnb.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import com.projects.airBnb.strategy.PricingService;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.param.RefundCreateParams;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;


@Service
@Slf4j
@RequiredArgsConstructor
public class BookingServiceImpli implements BookingService{
    private final GuestRepository guestRepository;

    private final ModelMapper modelMapper;
    private final BookingRepository bookingRepository;

    private final HotelRepository hotelRepository;
    private final RoomRepository roomRepository;
    private final InventoryRepository inventoryRepository;
    private final CheckoutSessionService checkoutSessionService;
    private final PricingService pricingService;

    @Value("${frontend.url}")
    private String frontendUrl;

    @Override
    @Transactional
    public BookingDTO initializeBooking(BookingRequest bookingRequest) {

        Hotel hotel =  hotelRepository.findById(bookingRequest.getHotelId()).orElseThrow(
                () -> new ResourceNotFoundException("Hotel Not Found With id: "+bookingRequest.getHotelId())
        );
        Room room = roomRepository.findById(bookingRequest.getRoomId()).orElseThrow(()-> new ResourceNotFoundException(
                "Room Not Found With id: "+bookingRequest.getRoomId()
        ));

        List<Inventory> inventories = inventoryRepository.findAndLockInventoriesForBooking(
                room.getId(),bookingRequest.getCheckInDate(),bookingRequest.getCheckOutDate(),bookingRequest.getRoomsCount()
        );

        long daysCount = ChronoUnit.DAYS.between(bookingRequest.getCheckInDate(),bookingRequest.getCheckOutDate())+1;
        if(inventories.size() != daysCount){
            throw new IllegalStateException("Room is not Available");
        }

//        for(Inventory inventory : inventories){
//            inventory.setReservedCount(inventory.getReservedCount()+ bookingRequest.getRoomsCount());
//        }
//        inventoryRepository.saveAll(inventories);

        inventoryRepository.initBooking(room.getId(),bookingRequest.getCheckInDate(),
                bookingRequest.getCheckOutDate(),bookingRequest.getRoomsCount());

        //dynamic pricing
        BigDecimal priceOfInventory = pricingService.calculateTotalPrice(inventories);
        BigDecimal totalPrice = priceOfInventory.multiply(BigDecimal.valueOf(bookingRequest.getRoomsCount()));

        Booking booking = Booking.builder()
                .bookingStatus(BookingStatus.RESERVED)
                .checkInTime(bookingRequest.getCheckInDate())
                .checkOutTime(bookingRequest.getCheckOutDate())
                .roomsCount(bookingRequest.getRoomsCount())
                .hotel(hotel)
                .room(room)
                .amount(totalPrice)
                .user(getCurrentUser())
                .build();
        bookingRepository.save(booking);
        return modelMapper.map(booking, BookingDTO.class);


    }

    @Override
    public BookingDTO addGuests(Long bookingId, List<GuestDTO> guests) {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(()-> new ResourceNotFoundException(
                "Booking Not Found With id: "+bookingId
        ));
        User user = getCurrentUser();
        if(!user.equals(booking.getUser())){
            throw new UnauthorizedException("Booking doesn't belong to this user with id :"+user.getId());
        }
        if(hasBookingExpired(booking)){
            throw new IllegalStateException("Booking Has Expired!!");
        }

        if(booking.getBookingStatus() != BookingStatus.RESERVED){
            throw new IllegalStateException("Booking is not in reserved State");
        }

        for(GuestDTO guest : guests){
            Guest guestE = modelMapper.map(guest, Guest.class);
            guestE.setUser(getCurrentUser());
            guestE = guestRepository.save(guestE);
            booking.getGuests().add(guestE);
        }
        booking.setBookingStatus(BookingStatus.GUESTS_ADDED);
        booking = bookingRepository.save(booking);
        return modelMapper.map(booking, BookingDTO.class);
    }

    @Override
    public String intialisePayment(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(
                () -> new ResourceNotFoundException("Booking Not Found With id: "+bookingId)
        );
        User user = getCurrentUser();
        if(!user.equals(booking.getUser())){
            throw new UnauthorizedException("Booking doesn't belong to this user with id :"+user.getId());
        }
        if(hasBookingExpired(booking)){
            throw new IllegalStateException("Booking Has Expired!!");
        }
        String sessionUrl=
                checkoutSessionService.getCheckOutSession(booking,frontendUrl+"/payment/success",frontendUrl+"/payment/cancelPayment");
        booking.setBookingStatus(BookingStatus.PAYMENT_PENDING);
        bookingRepository.save(booking);
        return sessionUrl;
    }

    @Transactional
    @Override
    public void capturePayment(Event event) {
        log.info("captured the event");
        if("checkout.session.completed".equals(event.getType())){
//            Session session = (Session) event.getDataObjectDeserializer().getObject().orElse(null);
            Session session = retriveSessionFromEvent(event);
            if (session==null || session.getId()==null) {
                return;
            }
            String sessionId = session.getId();
            Booking booking = bookingRepository.findByPaymentSessionId(sessionId).orElseThrow(
                    ()-> new ResourceNotFoundException("Payment with sessionId Not Found")
            );

            booking.setBookingStatus(BookingStatus.CONFIRMED);
            bookingRepository.save(booking);

            inventoryRepository.findAndLockReservedInventories(booking.getRoom().getId(),booking.getCheckInTime(),booking.getCheckOutTime(),
                    booking.getRoomsCount());
            inventoryRepository.confirmBooking(booking.getRoom().getId(),booking.getCheckInTime(),booking.getCheckOutTime(),
                    booking.getRoomsCount());

            log.info("Successfully Booked the Room!!");
        }else{
            log.warn("Unhandled Event Type: "+event.getType());
        }

    }

    @Override
    @Transactional
    public void cancelBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(
                () -> new ResourceNotFoundException("Booking Not Found With id: "+bookingId)
        );
        User user = getCurrentUser();
        if(!user.equals(booking.getUser())){
            throw new UnauthorizedException("Booking doesn't belong to this user with id :"+user.getId());
        }

        if(booking.getBookingStatus() != BookingStatus.CONFIRMED){
            throw new IllegalStateException("Only Confirmed bookings can be cancelled");
        }

        booking.setBookingStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        inventoryRepository.findAndLockReservedInventories(booking.getRoom().getId(),booking.getCheckInTime(),booking.getCheckOutTime(),
                booking.getRoomsCount());
        inventoryRepository.cancelBooking(booking.getRoom().getId(),booking.getCheckInTime(),booking.getCheckOutTime(),
                booking.getRoomsCount());

        try{
            Session session = Session.retrieve(booking.getPaymentSessionId());
            RefundCreateParams params =RefundCreateParams.builder()
                    .setPaymentIntent(session.getPaymentIntent())
                    .build();
            Refund.create(params);
        }
        catch (Exception e){
            throw new RuntimeException(e.getMessage());
        }
    }

    private Session retriveSessionFromEvent(Event event){
        log.info("Retrieving session from event");
        try{
            EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
            if(deserializer.getObject().isPresent()){
                return (Session) deserializer.getObject().get();
            }else{
                String rawJson = event.getData().getObject().toJson();
                ObjectMapper mapper = new ObjectMapper();
                JsonNode jsonNode = mapper.readTree(rawJson);
                String sessionId = jsonNode.get("id").asText();

                return Session.retrieve(sessionId);
            }
        }
        catch (Exception e){
            throw new ResourceNotFoundException("Session Not Found");
        }
    }

    public boolean hasBookingExpired(Booking booking){
        return booking.getCreatedAt().plusMinutes(10).isBefore(LocalDateTime.now());
    }
    public User getCurrentUser(){
        return (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

}
