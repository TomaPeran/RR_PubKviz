
package com.example.app.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(

    @NotBlank(message = "Trenutačna lozinka je obavezna")
    String currentPassword,

    @NotBlank(message = "Lozinka je obavezna")
    @Size(min = 8, max = 72,
          message = "Lozinka mora imati 8 do 72 znaka")
    String newPassword

) {}
