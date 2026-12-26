package com.example.scheduler.view.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record ConnectionRequestForm(@NotBlank @Email @Size(max = 254) String email) {
    public ConnectionRequestForm {
        if (email != null) email = email.strip().toLowerCase(Locale.ROOT);
    }
}
