package com.hotel.service;

import com.hotel.model.Room;
import com.hotel.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RoomService {

    @Autowired private RoomRepository roomRepository;

    public List<Room> getAllRooms() { return roomRepository.findAll(); }

    public Room getRoomById(Long id) { return roomRepository.findById(id).orElse(null); }

    /**
     * Search rooms with optional type and status filters plus price range.
     * Uses explicit query methods to avoid nullable JPQL param issues in SQLite.
     */
    public List<Room> searchRooms(String type, String status, double minPrice, double maxPrice) {
        boolean hasType   = type   != null && !type.isEmpty();
        boolean hasStatus = status != null && !status.isEmpty();

        if (hasType && hasStatus) {
            return roomRepository.findByTypeAndStatusAndPriceRange(type, status, minPrice, maxPrice);
        } else if (hasType) {
            return roomRepository.findByTypeAndPriceRange(type, minPrice, maxPrice);
        } else if (hasStatus) {
            return roomRepository.findByStatusAndPriceRange(status, minPrice, maxPrice);
        } else {
            return roomRepository.findByPriceRange(minPrice, maxPrice);
        }
    }

    public List<Room> getRoomsByStatus(String status) {
        return roomRepository.findByStatus(status);
    }

    public List<Room> findAvailableRoomsForDates(java.time.LocalDate checkIn, java.time.LocalDate checkOut) {
        return roomRepository.findAvailableRoomsForDates(checkIn, checkOut);
    }

    /** Mark a room Available immediately (manual override for Cleaning/Maintenance). */
    public String markAvailable(Long roomId) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) return "Room not found.";
        room.setStatus("Available");
        room.setCleaningStartedAt(null);
        roomRepository.save(room);
        return "success";
    }

    /** Set room to Maintenance (manager action — cannot be done on Occupied rooms). */
    public String setMaintenance(Long roomId) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) return "Room not found.";
        if ("Occupied".equals(room.getStatus())) return "Cannot set occupied room to maintenance.";
        room.setStatus("Maintenance");
        roomRepository.save(room);
        return "success";
    }

    public long countByStatus(String status) {
        return roomRepository.findByStatus(status).size();
    }

    public void deleteRoom(Long id) {
        roomRepository.deleteById(id);
    }
}
