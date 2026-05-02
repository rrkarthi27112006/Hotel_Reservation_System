package com.hotel.repository;
import com.hotel.model.Booking;
import com.hotel.model.Room;
import com.hotel.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    List<Booking> findAll();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    List<Booking> findByUser(User user);
    
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    List<Booking> findByStatus(String status);
    
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    List<Booking> findByUserOrderByCreatedAtDesc(User user);

    @Query("SELECT b FROM Booking b WHERE b.room = :room " +
           "AND b.status IN ('Reserved','CheckedIn') " +
           "AND b.plannedCheckIn < :checkOut AND b.plannedCheckOut > :checkIn")
    List<Booking> findOverlapping(@Param("room") Room room,
                                 @Param("checkIn") LocalDate checkIn,
                                 @Param("checkOut") LocalDate checkOut);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    @Query("SELECT b FROM Booking b WHERE b.plannedCheckIn = :today AND b.status = 'Reserved'")
    List<Booking> findTodayCheckIns(@Param("today") LocalDate today);

    @Query("SELECT b FROM Booking b WHERE b.plannedCheckOut = :today AND b.status = 'CheckedIn'")
    List<Booking> findTodayCheckOuts(@Param("today") LocalDate today);

    @Query("SELECT b FROM Booking b WHERE b.status = 'CheckedIn' AND b.plannedCheckOut < :today")
    List<Booking> findOverdueBookings(@Param("today") LocalDate today);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "room"})
    @Query("SELECT b FROM Booking b WHERE LOWER(b.user.name) LIKE :pattern")
    List<Booking> searchByCustomerName(@Param("pattern") String pattern);

    @Query("SELECT SUM(b.amountPaid) FROM Booking b WHERE b.status = 'CheckedOut'")
    Double getTotalRevenueSumRaw();

    long countByStatus(String status);
}
