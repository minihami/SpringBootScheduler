package com.example.scheduler.repository;

import com.example.scheduler.model.MemberConnection;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberConnectionRepository extends JpaRepository<MemberConnection, Long> {
    Optional<MemberConnection> findByLowerIdAndHigherId(Long lowerId, Long higherId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MemberConnection> findForUpdateByLowerIdAndHigherId(Long lowerId, Long higherId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MemberConnection> findForUpdateById(Long id);

    @Query("""
            select c from MemberConnection c join fetch c.requester join fetch c.recipient
            where (c.lowerId = ?1 or c.higherId = ?1) and c.status in (PENDING, ACCEPTED)
            order by c.updatedAt desc
            """)
    List<MemberConnection> findActive(Long memberId);
}
