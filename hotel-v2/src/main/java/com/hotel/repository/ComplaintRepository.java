package com.hotel.repository;
import com.hotel.model.Complaint;
import com.hotel.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByUser(User user);
}
