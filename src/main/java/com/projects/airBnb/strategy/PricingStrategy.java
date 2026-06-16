package com.projects.airBnb.strategy;

import com.projects.airBnb.entities.Inventory;

import java.math.BigDecimal;

public interface PricingStrategy {

    public BigDecimal calculatePrice(Inventory inventory);

}
