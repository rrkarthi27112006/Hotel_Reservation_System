package com.hotel.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "rooms", indexes = {
    @Index(name = "idx_room_status", columnList = "status"),
    @Index(name = "idx_room_type", columnList = "type"),
    @Index(name = "idx_room_price", columnList = "pricePerNight")
})
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Column(name = "room_number", unique = true)
    private String roomNumber;

    // Single, Double, Deluxe, Suite
    private String type;

    private double pricePerNight;

    // Available, Booked, Occupied, Cleaning, Maintenance
    private String status;

    private int capacity;

    private String amenities;

    private String description;

    // Floor number
    private int floor;

    // Time when room entered Cleaning status (for auto-transition back to Available)
    private LocalDateTime cleaningStartedAt;

    public Room() {
        this.status = "Available";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public double getPricePerNight() { return pricePerNight; }
    public void setPricePerNight(double pricePerNight) { this.pricePerNight = pricePerNight; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public String getAmenities() { return amenities; }
    public void setAmenities(String amenities) { this.amenities = amenities; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getFloor() { return floor; }
    public void setFloor(int floor) { this.floor = floor; }
    public LocalDateTime getCleaningStartedAt() { return cleaningStartedAt; }
    public void setCleaningStartedAt(LocalDateTime t) { this.cleaningStartedAt = t; }

    // Helper: is room available to book?
    public boolean isAvailableToBook() {
        return "Available".equals(this.status);
    }
}
