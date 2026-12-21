package com.tradewise.notificationservice.repository;

import com.tradewise.notificationservice.model.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserEmailOrderByCreatedAtDesc(String userEmail, Pageable pageable);

    Optional<Notification> findByIdAndUserEmail(Long id, String userEmail);

    long countByUserEmailAndReadFalse(String userEmail);

    @Modifying
    @Query("update Notification n set n.read = true where n.userEmail = :email and n.read = false")
    int markAllRead(@Param("email") String userEmail);
}
