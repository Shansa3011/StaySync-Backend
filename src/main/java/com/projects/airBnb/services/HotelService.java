package com.projects.airBnb.services;

import com.projects.airBnb.dto.HotelDTO;
import com.projects.airBnb.dto.HotelInfoDTO;
import com.projects.airBnb.entities.Hotel;
import java.util.*;

public interface HotelService {
    HotelDTO createNewHotel(HotelDTO hotelDTO);

    HotelDTO getHotel(Long id);

    List<HotelDTO> getAllHotels();

    HotelDTO updateHotelById(Long id,HotelDTO updateDTO);

    void deleteHotelById(Long id);

    void activateHotel(Long id);

    HotelInfoDTO getHotelInfoById(Long hotelid);

}
