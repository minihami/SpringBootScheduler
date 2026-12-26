package com.example.scheduler.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "member_connections", uniqueConstraints = @UniqueConstraint(
        name = "uk_connection_pair", columnNames = {"lower_id", "higher_id"}))
public class MemberConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lower_id", nullable = false, updatable = false)
    private Long lowerId;

    @Column(name = "higher_id", nullable = false, updatable = false)
    private Long higherId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private Member requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Member recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectionStatus status;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant respondedAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected MemberConnection() {
    }

    public MemberConnection(Member requester, Member recipient) {
        lowerId = Math.min(requester.getId(), recipient.getId());
        higherId = Math.max(requester.getId(), recipient.getId());
        if (lowerId.equals(higherId)) throw new IllegalArgumentException("자기 자신에게 요청할 수 없습니다.");
        requestFrom(requester, recipient);
    }

    public void requestFrom(Member requester, Member recipient) {
        if (lowerId != Math.min(requester.getId(), recipient.getId())
                || higherId != Math.max(requester.getId(), recipient.getId())) {
            throw new IllegalArgumentException("연결 대상이 일치하지 않습니다.");
        }
        if (status != null && status.isActive()) throw new IllegalStateException("이미 진행 중인 연결입니다.");
        this.requester = requester;
        this.recipient = recipient;
        status = ConnectionStatus.PENDING;
        createdAt = Instant.now();
        updatedAt = createdAt;
        respondedAt = null;
    }

    public void transitionTo(ConnectionStatus next) {
        boolean allowed = switch (next) {
            case ACCEPTED, REJECTED, CANCELED -> status == ConnectionStatus.PENDING;
            case DISCONNECTED -> status == ConnectionStatus.ACCEPTED;
            case PENDING -> false;
        };
        if (!allowed) throw new IllegalStateException("이미 처리되었거나 유효하지 않은 요청입니다.");
        status = next;
        updatedAt = Instant.now();
        if (next == ConnectionStatus.ACCEPTED || next == ConnectionStatus.REJECTED) {
            respondedAt = updatedAt;
        }
    }

    public Long getId() { return id; }
    public Member getRequester() { return requester; }
    public Member getRecipient() { return recipient; }
    public ConnectionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
