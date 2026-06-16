package com.projects.airBnb.services;

import com.projects.airBnb.dto.HotelDTO;
import com.projects.airBnb.dto.HotelPriceDto;
import com.projects.airBnb.dto.HotelSearchRequest;
import com.projects.airBnb.entities.Room;
import org.springframework.data.domain.Page;

public interface InventoryService {

    void initializeRoomFOrAYear(Room room);

    void deleteAllInventoriesOfRoom(Room room);

    Page<HotelPriceDto> searchHotels(HotelSearchRequest hotelSearchRequest);
}
