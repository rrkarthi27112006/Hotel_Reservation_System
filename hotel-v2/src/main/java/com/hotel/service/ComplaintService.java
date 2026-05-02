package com.hotel.service;

import com.hotel.model.Complaint;
import com.hotel.model.User;
import com.hotel.repository.ComplaintRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ComplaintService {
    @Autowired private ComplaintRepository complaintRepository;

    public String submit(User user, String type, String subject, String message) {
        Complaint c = new Complaint();
        c.setUser(user); c.setType(type); c.setSubject(subject); c.setMessage(message);
        complaintRepository.save(c);
        return "success";
    }

    public List<Complaint> getByUser(User user) { return complaintRepository.findByUser(user); }
    public List<Complaint> getAll() { return complaintRepository.findAll(); }

    public void resolve(Long id) {
        complaintRepository.findById(id).ifPresent(c -> {
            c.setStatus("Resolved");
            complaintRepository.save(c);
        });
    }
}
