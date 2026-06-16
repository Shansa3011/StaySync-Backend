package com.projects.airBnb.strategy;

import com.projects.airBnb.entities.Inventory;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;


@RequiredArgsConstructor
public class OccupancyPricingStrategy implements PricingStrategy{

    private final PricingStrategy wrapped;

    @Override
    public BigDecimal calculatePrice(Inventory inventory) {
        BigDecimal price = wrapped.calculatePrice(inventory);

        double occupancy = (double) inventory.getBookedCount() /inventory.getTotalCount();
        if(occupancy >= 0.8){
            price = price.multiply(BigDecimal.valueOf(1.4));
        }
        return price;
    }
}
