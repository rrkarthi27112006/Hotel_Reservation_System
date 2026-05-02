package com.hotel;

import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.repository.RoomRepository;
import com.hotel.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HotelApplication {

    public static void main(String[] args) {
        SpringApplication.run(HotelApplication.class, args);
    }

    @Bean
    CommandLineRunner seedData(UserRepository userRepo, RoomRepository roomRepo) {
        return args -> {

            // --- Seed system users ---
            if (userRepo.findByEmail("admin@hotel.com") == null) {
                User u = new User(); u.setName("Administrator"); u.setEmail("admin@hotel.com");
                u.setPassword("admin123"); u.setRole("ADMIN"); u.setPhone("9000000001");
                userRepo.save(u);
            }

            if (userRepo.findByEmail("reception@hotel.com") == null) {
                User u = new User(); u.setName("Front Desk"); u.setEmail("reception@hotel.com");
                u.setPassword("reception123"); u.setRole("RECEPTIONIST"); u.setPhone("9000000003");
                userRepo.save(u);
            }
            if (userRepo.findByEmail("guest@hotel.com") == null) {
                User u = new User(); u.setName("Demo Guest"); u.setEmail("guest@hotel.com");
                u.setPassword("guest123"); u.setRole("CUSTOMER"); u.setPhone("9000000004");
                userRepo.save(u);
            }

            // --- Seed rooms if none exist ---
            if (roomRepo.count() == 0) {
                // Floor 1: Single rooms 101-106
                String[][] singles = {
                    {"101","Single","WiFi, Smart TV, Work Desk","Cozy single room with city view"},
                    {"102","Single","WiFi, Smart TV","Compact single room, perfect for solo travellers"},
                    {"103","Single","WiFi, Smart TV, Mini Fridge","Single room with extra storage"},
                    {"104","Single","WiFi, Smart TV, City View","Single room with panoramic city view"},
                    {"105","Single","WiFi, Smart TV, Bath Tub","Single room with luxury bath"},
                    {"106","Single","WiFi, Smart TV, Balcony","Single room with private balcony"}
                };
                for (String[] d : singles) {
                    Room r = new Room(); r.setRoomNumber(d[0]); r.setType(d[1]);
                    r.setPricePerNight(2000); r.setCapacity(1); r.setFloor(1);
                    r.setAmenities(d[2]); r.setDescription(d[3]); r.setStatus("Available");
                    roomRepo.save(r);
                }

                // Floor 2: Double rooms 201-206
                String[][] doubles = {
                    {"201","Double","WiFi, Smart TV, AC, Mini Fridge","Spacious double room with garden view"},
                    {"202","Double","WiFi, Smart TV, AC, Work Desk","Double room ideal for business travellers"},
                    {"203","Double","WiFi, Smart TV, AC, Bathtub","Double room with luxurious bath"},
                    {"204","Double","WiFi, Smart TV, AC, City View","Double room with breathtaking city panorama"},
                    {"205","Double","WiFi, Smart TV, AC, Sofa","Double room with sitting lounge"},
                    {"206","Double","WiFi, Smart TV, AC, Balcony","Double room with private balcony"}
                };
                for (String[] d : doubles) {
                    Room r = new Room(); r.setRoomNumber(d[0]); r.setType(d[1]);
                    r.setPricePerNight(3500); r.setCapacity(2); r.setFloor(2);
                    r.setAmenities(d[2]); r.setDescription(d[3]); r.setStatus("Available");
                    roomRepo.save(r);
                }

                // Floor 3: Deluxe rooms 301-304
                String[][] deluxe = {
                    {"301","Deluxe","WiFi, Smart TV, AC, Breakfast, Mini Bar, Jacuzzi","Luxury deluxe room with full amenities"},
                    {"302","Deluxe","WiFi, Smart TV, AC, Breakfast, Mini Bar, Sea View","Deluxe room with stunning sea view"},
                    {"303","Deluxe","WiFi, Smart TV, AC, Breakfast, Mini Bar, Butler","Deluxe room with personal butler service"},
                    {"304","Deluxe","WiFi, Smart TV, AC, Breakfast, Mini Bar, Terrace","Deluxe room with private terrace"}
                };
                for (String[] d : deluxe) {
                    Room r = new Room(); r.setRoomNumber(d[0]); r.setType(d[1]);
                    r.setPricePerNight(5000); r.setCapacity(3); r.setFloor(3);
                    r.setAmenities(d[2]); r.setDescription(d[3]); r.setStatus("Available");
                    roomRepo.save(r);
                }

                // Floor 4: Suites 401-402
                String[][] suites = {
                    {"401","Suite","WiFi, Smart TV, AC, Breakfast, Full Bar, Jacuzzi, Living Room, Dining Area","Presidential suite with all luxury amenities"},
                    {"402","Suite","WiFi, Smart TV, AC, Breakfast, Full Bar, Jacuzzi, Private Pool","Penthouse suite with exclusive private pool"}
                };
                for (String[] d : suites) {
                    Room r = new Room(); r.setRoomNumber(d[0]); r.setType(d[1]);
                    r.setPricePerNight(10000); r.setCapacity(4); r.setFloor(4);
                    r.setAmenities(d[2]); r.setDescription(d[3]); r.setStatus("Available");
                    roomRepo.save(r);
                }
            }
        };
    }
}
