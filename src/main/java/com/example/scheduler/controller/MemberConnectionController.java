package com.example.scheduler.controller;

import com.example.scheduler.model.ConnectionStatus;
import com.example.scheduler.service.MemberConnectionService;
import com.example.scheduler.view.form.ConnectionRequestForm;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/connections")
public class MemberConnectionController {
    private final MemberConnectionService service;

    public MemberConnectionController(MemberConnectionService service) {
        this.service = service;
    }

    @GetMapping({"", "/search"})
    public String page(Principal principal, @Valid @ModelAttribute ConnectionRequestForm form,
                       BindingResult errors, Model model) {
        String me = principal.getName();
        model.addAttribute("lists", service.overview(me));
        if (form.email() != null) {
            if (errors.hasErrors()) {
                model.addAttribute("error", "올바른 이메일을 입력해 주세요.");
            } else if (me.equals(form.email())) {
                model.addAttribute("error", "자기 자신에게 요청할 수 없습니다.");
            } else {
                try {
                    model.addAttribute("result", service.search(me, form.email()));
                } catch (ResponseStatusException ex) {
                    if (ex.getStatusCode() != HttpStatus.NOT_FOUND) throw ex;
                    model.addAttribute("error", "해당 이메일로 가입한 회원이 없습니다.");
                }
            }
        }
        return "connections";
    }

    @PostMapping("/request")
    public String request(Principal principal, @Valid @ModelAttribute ConnectionRequestForm form,
                          BindingResult errors, RedirectAttributes flash) {
        if (errors.hasErrors()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        service.request(principal.getName(), form.email());
        return done(flash, "연결 요청을 보냈습니다.");
    }

    @PostMapping("/{id}/accept")
    public String accept(Principal principal, @PathVariable Long id, RedirectAttributes flash) {
        service.change(principal.getName(), id, ConnectionStatus.ACCEPTED);
        return done(flash, "연결 요청을 수락했습니다.");
    }

    @PostMapping("/{id}/reject")
    public String reject(Principal principal, @PathVariable Long id, RedirectAttributes flash) {
        service.change(principal.getName(), id, ConnectionStatus.REJECTED);
        return done(flash, "연결 요청을 거절했습니다.");
    }

    @PostMapping("/{id}/cancel")
    public String cancel(Principal principal, @PathVariable Long id, RedirectAttributes flash) {
        service.change(principal.getName(), id, ConnectionStatus.CANCELED);
        return done(flash, "보낸 요청을 취소했습니다.");
    }

    @PostMapping("/{id}/disconnect")
    public String disconnect(Principal principal, @PathVariable Long id, RedirectAttributes flash) {
        service.change(principal.getName(), id, ConnectionStatus.DISCONNECTED);
        return done(flash, "연결을 해제했습니다.");
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflict(Principal principal, Model model) {
        model.addAttribute("lists", service.overview(principal.getName()));
        model.addAttribute("error", "이미 처리된 요청입니다. 현재 연결 상태를 확인해 주세요.");
        return "connections";
    }

    private String done(RedirectAttributes flash, String message) {
        flash.addFlashAttribute("message", message);
        return "redirect:/connections";
    }
}
