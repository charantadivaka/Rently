package com.rently.repository;

import com.rently.model.ChatRoom;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByBookingId(Long bookingId);

    @EntityGraph(attributePaths = {"booking", "owner", "renter"})
    List<ChatRoom> findByOwnerIdOrRenterIdOrderByCreatedAtDesc(Long ownerId, Long renterId);

    @Query("SELECT COUNT(r) > 0 FROM ChatRoom r WHERE r.id = :roomId AND (r.owner.email = :email OR r.renter.email = :email)")
    boolean isParticipant(@Param("roomId") Long roomId, @Param("email") String email);
}
