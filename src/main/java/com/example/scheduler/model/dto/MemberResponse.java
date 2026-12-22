package com.example.scheduler.model.dto;

import com.example.scheduler.model.Member;
import java.time.Instant;

public record MemberResponse(Long id, String email, String name, Instant createdAt) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getName(), member.getCreatedAt());
    }
}
