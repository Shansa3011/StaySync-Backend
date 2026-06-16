package com.projects.airBnb.services;

import com.projects.airBnb.dto.HotelPriceDto;
import com.projects.airBnb.dto.HotelSearchRequest;
import com.projects.airBnb.entities.Inventory;
import com.projects.airBnb.entities.Room;
import com.projects.airBnb.repositories.HotelMinPriceRepository;
import com.projects.airBnb.repositories.InventoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryServiceImpli implements InventoryService{
    private final HotelMinPriceRepository hotelMinPriceRepository;
    private final ModelMapper modelMapper;
    private final InventoryRepository inventoryRepository;

    @Override
    public void initializeRoomFOrAYear(Room room) {
        LocalDate today = LocalDate.now();
        LocalDate expiryDate = today.plusYears(1);
        for(; !today.isAfter(expiryDate);today = today.plusDays(1)){
            Inventory inventory = Inventory.builder()
                    .hotel(room.getHotel())
                    .room(room)
                    .city(room.getHotel().getCity())
                    .price(room.getBasePrice())
                    .closed(false)
                    .surgeFactor(BigDecimal.ONE)
                    .totalCount(room.getTotalCount())
                    .bookedCount(0)
                    .reservedCount(0)
                    .date(today)
                    .build();
            inventoryRepository.save(inventory);
        }
    }

    @Override
    public void deleteAllInventoriesOfRoom(Room room) {
        LocalDate today = LocalDate.now();
        inventoryRepository.deleteByRoom(room);
    }

    @Override
    public Page<HotelPriceDto> searchHotels(HotelSearchRequest hotelSearchRequest) {
        Pageable page = PageRequest.of(hotelSearchRequest.getPage(),hotelSearchRequest.getSize());
        long daysCount = ChronoUnit.DAYS.between(hotelSearchRequest.getStartDate(),
                hotelSearchRequest.getEndDate())+1;
        Page<HotelPriceDto> hotelsPage = hotelMinPriceRepository.searchHotelsWithInAvailableInventory(
                hotelSearchRequest.getCity(), hotelSearchRequest.getStartDate(),
                hotelSearchRequest.getEndDate(),hotelSearchRequest.getRoomsCount(),
                daysCount,page
        );
        return hotelsPage;
    }
}
