package com.projects.airBnb.strategy;

import com.projects.airBnb.entities.Inventory;
import java.util.List;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class PricingService {

    public BigDecimal calculateThePriceOftheRoom(Inventory inventory){

        PricingStrategy pricing = new BasePricingStrategy();

        pricing =new SurgePricingStrategy(pricing);
        pricing = new OccupancyPricingStrategy(pricing);
        pricing = new UrgencyPricingStrategy(pricing);
        pricing = new HolidayPricingStrategy(pricing);

        return pricing.calculatePrice(inventory);
    }

    public BigDecimal calculateTotalPrice(List<Inventory> inventoryList){
        return inventoryList.stream()
                .map(this::calculateThePriceOftheRoom)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

}
