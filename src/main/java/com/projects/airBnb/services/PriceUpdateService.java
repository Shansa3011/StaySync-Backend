package com.projects.airBnb.services;

import com.projects.airBnb.entities.Hotel;
import com.projects.airBnb.entities.HotelMinPrice;
import com.projects.airBnb.entities.Inventory;
import com.projects.airBnb.repositories.HotelMinPriceRepository;
import com.projects.airBnb.repositories.HotelRepository;
import com.projects.airBnb.repositories.InventoryRepository;
import com.projects.airBnb.strategy.PricingService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

import java.time.LocalDate;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PriceUpdateService {

    private final InventoryRepository inventoryRepository;
    private final HotelRepository hotelRepository;
    private final HotelMinPriceRepository hotelMinPriceRepository;
    private final PricingService pricingService;

    @Scheduled(cron = "0 0 * * * *")
//    @Scheduled(cron = "*/5 * * * * *")
    public void updateHotelsAlongPrices(){

        int page=0;int batch_size=100;
        while(true){
            Page<Hotel> hotelsPage = hotelRepository.findAll(PageRequest.of(page,batch_size));
            if(hotelsPage.isEmpty()){break;}
            hotelsPage.getContent().forEach(this::updateHotelPrices);
            page++;
        }

    }
    private void updateHotelPrices(Hotel hotel){
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = LocalDate.now().plusYears(1);

        List<Inventory> inventories = inventoryRepository.findByHotelAndDateBetween(hotel,startDate,endDate);

        updateInventoriesPrice(inventories);
        updateHotelMinPrice(hotel,startDate,endDate,inventories);

    }

    private void updateHotelMinPrice(Hotel hotel, LocalDate startDate, LocalDate endDate, List<Inventory> inventories) {
        Map<LocalDate,BigDecimal> datesWithPrices = inventories.stream()
                .collect(Collectors.groupingBy(
                        Inventory::getDate,
                        Collectors.mapping(Inventory::getPrice,Collectors.minBy(Comparator.naturalOrder())))
                ).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey,e -> e.getValue().orElse(BigDecimal.ZERO)));
        List<HotelMinPrice> hotelsUpdated = new ArrayList<>();
        datesWithPrices.forEach((date,price) -> {
            HotelMinPrice hotelMinPrice = hotelMinPriceRepository.findByHotelAndDate(hotel,date)
                    .orElse(new HotelMinPrice(hotel,date));
            hotelMinPrice.setPrice(price);
            hotelsUpdated.add(hotelMinPrice);
        });
        hotelMinPriceRepository.saveAll(hotelsUpdated);

    }

    private void updateInventoriesPrice(List<Inventory> inventories){
        inventories.forEach(inventory -> {
            BigDecimal updatedPrice = pricingService.calculateThePriceOftheRoom(inventory);
            inventory.setPrice(updatedPrice);
        });
        inventoryRepository.saveAll(inventories);
    }



}
