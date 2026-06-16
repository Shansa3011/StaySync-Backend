package com.projects.airBnb.strategy;

import com.projects.airBnb.entities.Inventory;
import lombok.RequiredArgsConstructor;
import java.math.BigDecimal;


@RequiredArgsConstructor
public class HolidayPricingStrategy implements PricingStrategy{

    private final PricingStrategy wrapped;

    @Override
    public BigDecimal calculatePrice(Inventory inventory) {
        BigDecimal price = wrapped.calculatePrice(inventory);

        boolean isTodayAHoliday = true;
        if(isTodayAHoliday){
            price = price.multiply(BigDecimal.valueOf(1.45));
        }
        return price;
    }
}
