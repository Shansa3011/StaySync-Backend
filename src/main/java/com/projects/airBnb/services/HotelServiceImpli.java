package com.projects.airBnb.services;

import com.projects.airBnb.dto.HotelDTO;
import com.projects.airBnb.dto.HotelInfoDTO;
import com.projects.airBnb.dto.RoomDTO;
import com.projects.airBnb.entities.Hotel;
import com.projects.airBnb.entities.Room;
import com.projects.airBnb.entities.User;
import com.projects.airBnb.exceptions.ResourceNotFoundException;
import com.projects.airBnb.exceptions.UnauthorizedException;
import com.projects.airBnb.repositories.HotelRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class HotelServiceImpli implements HotelService{

    private final HotelRepository hotelRepository;
    private final InventoryService inventoryService;
    private final RoomService roomService;
    private final ModelMapper mapper;

    @Override
    public HotelDTO createNewHotel(HotelDTO hotelDTO) {
        log.info("Creating New Hotel!!");
        Hotel newHotel=mapper.map(hotelDTO,Hotel.class);
        newHotel.setActive(false);

        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        newHotel.setOwner(user);

        newHotel=hotelRepository.save(newHotel);
        log.info("Created the Hotel!!");
        return mapper.map(newHotel,HotelDTO.class);
    }

    @Override
    public HotelDTO getHotel(Long id) {
        log.info("Searching For Hotel with Id: "+id);
        Hotel hotel = hotelRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(user.equals(hotel.getOwner())){
            throw new UnauthorizedException("Hotel With Specified Id is Owned By User!!");
        }
        return mapper.map(hotel,HotelDTO.class);
    }

    @Override
    public List<HotelDTO> getAllHotels() {
        List<Hotel> hotels=hotelRepository.findAll();
        List<HotelDTO> allHotels=hotels.stream()
                .map(h -> mapper.map(h,HotelDTO.class))
                .toList();
        return allHotels;
    }

    @Override
    public HotelDTO updateHotelById(Long id, HotelDTO updateDTO) {
        log.info("updating the hotel!!");
        Hotel foundHotel = hotelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel with id is NOt Found!!"));
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(!user.equals(foundHotel.getOwner())){
            throw new UnauthorizedException("Hotel With Specified Id is Owned By User!!");
        }
        mapper.map(updateDTO, foundHotel);
        foundHotel.setId(id);
        foundHotel = hotelRepository.save(foundHotel);
        return mapper.map(foundHotel,HotelDTO.class);
    }

    @Override
    @Transactional
    public void deleteHotelById(Long id) {
        Hotel hotel = hotelRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(!user.equals(hotel.getOwner())){
            throw new UnauthorizedException("Hotel With Specified Id is Owned By User!!");
        }
        for(Room room : hotel.getRooms()){
            inventoryService.deleteAllInventoriesOfRoom(room);
            roomService.deleteRoomById(room.getId());
        }
        hotelRepository.deleteById(id);
    }

    @Override
    @Transactional
    public void activateHotel(Long id) {
        log.info("Activating Hotel with Id: "+id);
        Hotel hotel = hotelRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel With Specified Id is Found!"));
        hotel.setActive(true);
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if(!user.equals(hotel.getOwner())){
            throw new UnauthorizedException("Hotel With Specified Id is Owned By User!!");
        }
        for(Room room: hotel.getRooms()){
            inventoryService.initializeRoomFOrAYear(room);
        }
    }

    @Override
    public HotelInfoDTO getHotelInfoById(Long hotelid) {
        Hotel hotel = hotelRepository.findById(hotelid)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel with specified is not found!!"));
        List<RoomDTO> rooms = hotel.getRooms()
                .stream()
                .map((element) -> mapper.map(element, RoomDTO.class))
                .toList();
        return new HotelInfoDTO(mapper.map(hotel,HotelDTO.class),rooms);
    }
}
