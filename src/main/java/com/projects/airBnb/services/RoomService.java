package com.projects.airBnb.services;

import com.projects.airBnb.dto.RoomDTO;
import org.xml.sax.helpers.LocatorImpl;

import java.util.*;

public interface RoomService {

    RoomDTO createNewRoom(Long hotelId,RoomDTO roomDTO);

    List<RoomDTO> getAllRoomsInAHotel(Long hotelId);

    RoomDTO getRoomById(Long roomId);

    void deleteRoomById(Long id);

}
