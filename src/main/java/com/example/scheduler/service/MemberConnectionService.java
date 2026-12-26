package com.example.scheduler.service;

import com.example.scheduler.model.ConnectionStatus;
import com.example.scheduler.model.Member;
import com.example.scheduler.model.MemberConnection;
import com.example.scheduler.model.dto.ConnectionResponse;
import com.example.scheduler.model.dto.MemberSearchResponse;
import com.example.scheduler.repository.MemberConnectionRepository;
import com.example.scheduler.repository.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class MemberConnectionService {
    private final MemberRepository members;
    private final MemberConnectionRepository connections;

    public MemberConnectionService(MemberRepository members, MemberConnectionRepository connections) {
        this.members = members;
        this.connections = connections;
    }

    public record Overview(List<ConnectionResponse> incoming, List<ConnectionResponse> outgoing,
                           List<ConnectionResponse> connected) {}

    public Overview overview(String email) {
        Long me = member(email).getId();
        var lists = new Overview(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (var connection : connections.findActive(me)) {
            boolean sent = connection.getRequester().getId().equals(me);
            Member other = sent ? connection.getRecipient() : connection.getRequester();
            var row = new ConnectionResponse(connection.getId(), other.getName(), other.getEmail());
            if (connection.getStatus() == ConnectionStatus.ACCEPTED) lists.connected().add(row);
            else if (sent) lists.outgoing().add(row);
            else lists.incoming().add(row);
        }
        return lists;
    }

    public MemberSearchResponse search(String email, String target) {
        long me = member(email).getId();
        Member other = member(target);
        long id = other.getId();
        boolean active = connections.findByLowerIdAndHigherId(Math.min(me, id), Math.max(me, id))
                .map(c -> c.getStatus().isActive()).orElse(false);
        return new MemberSearchResponse(other.getName(), other.getEmail(), me != id && !active);
    }

    @Transactional
    public void request(String email, String target) {
        Member from = member(email);
        Member to = member(target);
        long lower = Math.min(from.getId(), to.getId());
        long higher = Math.max(from.getId(), to.getId());
        if (lower == higher) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "자기 자신에게 요청할 수 없습니다.");
        }

        // 첫 요청에는 잠글 연결 행이 없으므로 양쪽 요청이 같은 회원 행을 먼저 잠근다.
        members.findForUpdateById(lower).orElseThrow();
        connections.findForUpdateByLowerIdAndHigherId(lower, higher).ifPresentOrElse(
                existing -> existing.requestFrom(from, to),
                () -> connections.save(new MemberConnection(from, to)));
    }

    @Transactional
    public void change(String email, Long id, ConnectionStatus next) {
        Long me = member(email).getId();
        var connection = connections.findForUpdateById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "연결을 찾을 수 없습니다."));
        boolean sender = connection.getRequester().getId().equals(me);
        boolean receiver = connection.getRecipient().getId().equals(me);
        boolean allowed = switch (next) {
            case ACCEPTED, REJECTED -> receiver;
            case CANCELED -> sender;
            case DISCONNECTED -> sender || receiver;
            case PENDING -> false;
        };
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "처리 권한이 없습니다.");
        connection.transitionTo(next);
    }

    private Member member(String email) {
        return members.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));
    }
}
