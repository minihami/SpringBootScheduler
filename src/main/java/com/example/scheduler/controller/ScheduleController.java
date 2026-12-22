package com.example.scheduler.controller;

import com.example.scheduler.model.dto.ScheduleSummary;
import com.example.scheduler.service.ScheduleService;
import com.example.scheduler.view.form.ScheduleForm;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/schedules")
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        model.addAttribute("schedules", scheduleService.findMine(principal.getName()));
        model.addAttribute("scheduleForm", new ScheduleForm());
        return "schedules";
    }

    @PostMapping
    public String create(Principal principal,
                         @Valid @ModelAttribute("scheduleForm") ScheduleForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (!validTimeRange(form, bindingResult)) {
            model.addAttribute("schedules", scheduleService.findMine(principal.getName()));
            return "schedules";
        }
        scheduleService.create(principal.getName(), form.getTitle(), form.getDescription(),
                form.getStartsAt(), form.getEndsAt(), form.isHidden());
        return "redirect:/schedules";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Principal principal, Model model) {
        ScheduleSummary schedule = scheduleService.findMine(principal.getName(), id);
        model.addAttribute("scheduleId", id);
        model.addAttribute("scheduleForm", ScheduleForm.from(schedule));
        return "schedule-edit";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         Principal principal,
                         @Valid @ModelAttribute("scheduleForm") ScheduleForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (!validTimeRange(form, bindingResult)) {
            model.addAttribute("scheduleId", id);
            return "schedule-edit";
        }
        scheduleService.update(principal.getName(), id, form.getTitle(), form.getDescription(),
                form.getStartsAt(), form.getEndsAt(), form.isHidden());
        return "redirect:/schedules";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Principal principal) {
        scheduleService.delete(principal.getName(), id);
        return "redirect:/schedules";
    }

    private boolean validTimeRange(ScheduleForm form, BindingResult bindingResult) {
        if (form.getStartsAt() != null && form.getEndsAt() != null
                && !form.getEndsAt().isAfter(form.getStartsAt())) {
            bindingResult.rejectValue("endsAt", "invalidRange", "종료 시각은 시작 시각보다 뒤여야 합니다.");
        }
        return !bindingResult.hasErrors();
    }
}
