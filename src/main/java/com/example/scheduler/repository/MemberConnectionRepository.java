package com.example.scheduler.repository;

import com.example.scheduler.model.MemberConnection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberConnectionRepository extends JpaRepository<MemberConnection, Long> {
    boolean existsByRequesterIdAndRecipientId(Long requesterId, Long recipientId);
}
