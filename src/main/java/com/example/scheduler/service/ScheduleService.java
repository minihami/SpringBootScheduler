package com.example.scheduler.service;

import com.example.scheduler.model.Member;
import com.example.scheduler.model.Schedule;
import com.example.scheduler.model.ScheduleVisibility;
import com.example.scheduler.model.dto.ScheduleSummary;
import com.example.scheduler.repository.MemberRepository;
import com.example.scheduler.repository.ScheduleRepository;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScheduleService {

    private final MemberRepository memberRepository;
    private final ScheduleRepository scheduleRepository;

    public ScheduleService(MemberRepository memberRepository, ScheduleRepository scheduleRepository) {
        this.memberRepository = memberRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Transactional(readOnly = true)
    public List<ScheduleSummary> findMine(String email) {
        Member owner = findMember(email);
        return scheduleRepository.findByOwnerId(owner.getId()).stream()
                .map(ScheduleSummary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ScheduleSummary findMine(String email, Long scheduleId) {
        Member owner = findMember(email);
        return findOwnedSchedule(scheduleId, owner.getId()).map(ScheduleSummary::from)
                .orElseThrow(() -> notFound());
    }

    @Transactional
    public void create(String email, String title, String description,
                       java.time.LocalDateTime startsAt, java.time.LocalDateTime endsAt, boolean hidden) {
        Member owner = findMember(email);
        Schedule schedule = new Schedule(owner, title.trim(), normalizeDescription(description),
                startsAt.atZone(ZoneId.systemDefault()).toInstant(),
                endsAt.atZone(ZoneId.systemDefault()).toInstant());
        if (hidden) {
            schedule.update(title.trim(), normalizeDescription(description),
                    startsAt.atZone(ZoneId.systemDefault()).toInstant(),
                    endsAt.atZone(ZoneId.systemDefault()).toInstant(), ScheduleVisibility.HIDDEN);
        }
        scheduleRepository.save(schedule);
    }

    @Transactional
    public void update(String email, Long scheduleId, String title, String description,
                       java.time.LocalDateTime startsAt, java.time.LocalDateTime endsAt, boolean hidden) {
        Member owner = findMember(email);
        Schedule schedule = findOwnedSchedule(scheduleId, owner.getId()).orElseThrow(this::notFound);
        schedule.update(title.trim(), normalizeDescription(description),
                startsAt.atZone(ZoneId.systemDefault()).toInstant(),
                endsAt.atZone(ZoneId.systemDefault()).toInstant(),
                hidden ? ScheduleVisibility.HIDDEN : ScheduleVisibility.SHARED);
    }

    @Transactional
    public void delete(String email, Long scheduleId) {
        Member owner = findMember(email);
        Schedule schedule = findOwnedSchedule(scheduleId, owner.getId()).orElseThrow(this::notFound);
        scheduleRepository.delete(schedule);
    }

    private Member findMember(String email) {
        return memberRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(this::notFound);
    }

    private java.util.Optional<Schedule> findOwnedSchedule(Long scheduleId, Long ownerId) {
        return scheduleRepository.findByIdAndOwnerId(scheduleId, ownerId);
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "요청한 회원 또는 일정을 찾을 수 없습니다.");
    }
}
