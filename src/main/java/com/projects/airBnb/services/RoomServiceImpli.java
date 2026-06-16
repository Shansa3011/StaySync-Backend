package com.projects.airBnb.services;

import com.projects.airBnb.dto.RoomDTO;
import com.projects.airBnb.entities.Hotel;
import com.projects.airBnb.entities.Room;
import com.projects.airBnb.entities.User;
import com.projects.airBnb.exceptions.ResourceNotFoundException;
import com.projects.airBnb.exceptions.UnauthorizedException;
import com.projects.airBnb.repositories.HotelRepository;
import com.projects.airBnb.repositories.RoomRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoomServiceImpli implements RoomService{

    private final RoomRepository roomRepository;
    private final HotelRepository hotelRepository;
    private final InventoryService inventoryService;
    private final ModelMapper mapper;

    @Override
    @Transactional
    public RoomDTO createNewRoom(Long hotelId,RoomDTO roomDTO) {
        log.info("creating new room in a hotel!!");
        Hotel hotel = hotelRepository
                .findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(!user.equals(hotel.getOwner())){
            throw new UnauthorizedException("This User does not own this hotel with id: "+hotelId);
        }
        Room toBeSaved = mapper.map(roomDTO,Room.class);
        toBeSaved.setHotel(hotel);
        toBeSaved= roomRepository.save(toBeSaved);

        if(hotel.isActive()){
            inventoryService.initializeRoomFOrAYear(toBeSaved);
        }

        return mapper.map(toBeSaved,RoomDTO.class);
    }

    @Override
    public List<RoomDTO> getAllRoomsInAHotel(Long hotelId) {
        Hotel hotel = hotelRepository
                .findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));

        return hotel.getRooms()
                .stream()
                .map((element) -> mapper.map(element, RoomDTO.class))
                .toList();
    }

    @Override
    public RoomDTO getRoomById(Long roomId) {
        log.info("Getting the room By roomId");
        Room room = roomRepository
                .findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        return mapper.map(room, RoomDTO.class);
    }

    @Override
    @Transactional
    public void deleteRoomById(Long id) {
        Room room = roomRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(user.equals(room.getHotel().getOwner())){
            throw new UnauthorizedException("This User does not qwn this room with id: "+room.getId());
        }
        inventoryService.deleteAllInventoriesOfRoom(room);

        roomRepository.deleteById(id);

    }
}
