package com.projects.airBnb.controllers;

import com.projects.airBnb.dto.HotelDTO;
import com.projects.airBnb.dto.HotelInfoDTO;
import com.projects.airBnb.dto.HotelPriceDto;
import com.projects.airBnb.dto.HotelSearchRequest;
import com.projects.airBnb.services.HotelService;
import com.projects.airBnb.services.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/hotels")
public class HotelBrowseController {

    private final InventoryService inventoryService;
    private final HotelService hotelService;

    @GetMapping("/search")
    public ResponseEntity<Page<HotelPriceDto>> searchHotels(@RequestBody HotelSearchRequest hotelSearchRequest){
        var page = inventoryService.searchHotels(hotelSearchRequest);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/{hotelid}/info")
    public ResponseEntity<HotelInfoDTO> getHotelInformationById(@PathVariable Long hotelid){
        return ResponseEntity.ok(hotelService.getHotelInfoById(hotelid));
    }

}
