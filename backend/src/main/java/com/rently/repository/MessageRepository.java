package com.rently.repository;

import com.rently.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    @EntityGraph(attributePaths = {"sender"})
    Page<Message> findByRoomIdAndDeletedFalseOrderBySentAtDesc(Long roomId, Pageable pageable);

    @Modifying
    @Transactional
    @Query("UPDATE Message m SET m.read = true WHERE m.room.id = :roomId AND m.sender.id != :userId")
    void markAllAsRead(@Param("roomId") Long roomId, @Param("userId") Long userId);

    long countByRoomIdAndReadFalseAndSenderIdNot(Long roomId, Long userId);
}
