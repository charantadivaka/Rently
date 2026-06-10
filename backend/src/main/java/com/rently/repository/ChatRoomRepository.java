package com.rently.repository;

import com.rently.model.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByBookingId(Long bookingId);
    List<ChatRoom> findByOwnerIdOrRenterIdOrderByCreatedAtDesc(Long ownerId, Long renterId);
}
