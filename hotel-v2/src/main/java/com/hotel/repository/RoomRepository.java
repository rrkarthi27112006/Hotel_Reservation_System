package com.hotel.repository;
import com.hotel.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByStatus(String status);
    List<Room> findByType(String type);
    List<Room> findByTypeAndStatus(String type, String status);
    List<Room> findByStatusOrderByRoomNumberAsc(String status);

    @Query("SELECT r FROM Room r WHERE r.pricePerNight >= :minPrice AND r.pricePerNight <= :maxPrice ORDER BY r.pricePerNight ASC")
    List<Room> findByPriceRange(@Param("minPrice") double minPrice, @Param("maxPrice") double maxPrice);

    @Query("SELECT r FROM Room r WHERE r.type = :type AND r.pricePerNight >= :minPrice AND r.pricePerNight <= :maxPrice ORDER BY r.pricePerNight ASC")
    List<Room> findByTypeAndPriceRange(@Param("type") String type, @Param("minPrice") double minPrice, @Param("maxPrice") double maxPrice);

    @Query("SELECT r FROM Room r WHERE r.status = :status AND r.pricePerNight >= :minPrice AND r.pricePerNight <= :maxPrice ORDER BY r.pricePerNight ASC")
    List<Room> findByStatusAndPriceRange(@Param("status") String status, @Param("minPrice") double minPrice, @Param("maxPrice") double maxPrice);

    @Query("SELECT r FROM Room r WHERE r.type = :type AND r.status = :status AND r.pricePerNight >= :minPrice AND r.pricePerNight <= :maxPrice ORDER BY r.pricePerNight ASC")
    List<Room> findByTypeAndStatusAndPriceRange(@Param("type") String type, @Param("status") String status, @Param("minPrice") double minPrice, @Param("maxPrice") double maxPrice);

    @Query("SELECT r FROM Room r WHERE r.status != 'Maintenance' AND r.id NOT IN " +
           "(SELECT b.room.id FROM Booking b WHERE b.status IN ('Reserved','CheckedIn') " +
           "AND b.plannedCheckIn < :checkOut AND b.plannedCheckOut > :checkIn)")
    List<Room> findAvailableRoomsForDates(@Param("checkIn") java.time.LocalDate checkIn, @Param("checkOut") java.time.LocalDate checkOut);
}
