package com.example.scheduler.controller;

import com.example.scheduler.model.dto.SignupRequest;
import com.example.scheduler.service.MemberService;
import com.example.scheduler.view.form.SignupForm;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/signup")
public class SignupPageController {

    private final MemberService memberService;

    public SignupPageController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public String showSignupForm(Model model) {
        model.addAttribute("signupForm", new SignupForm());
        return "signup";
    }

    @PostMapping
    public String signup(@Valid @ModelAttribute("signupForm") SignupForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return "signup";
        }

        try {
            memberService.signup(new SignupRequest(form.getEmail(), form.getPassword(), form.getName()));
            return "redirect:/?registered";
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                bindingResult.rejectValue("email", "duplicate", "이미 가입된 이메일입니다.");
                return "signup";
            }
            throw exception;
        }
    }
}
