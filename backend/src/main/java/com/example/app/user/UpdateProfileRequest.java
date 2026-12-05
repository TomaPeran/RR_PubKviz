
package com.example.app.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(

    @NotBlank(message = "Ime je obavezno")
    @Size(max = 100, message = "Ime može imati najviše 100 znakova")
    String name,

    @NotBlank(message = "Korisničko ime je obavezno")
    @Size(min = 3, max = 50,
          message = "Korisničko ime mora imati 3 do 50 znakova")
    @Pattern(
        regexp = "^[A-Za-z0-9._-]*$",
        message = "Korisničko ime smije sadržavati samo slova, brojke, točku, crticu i podvlaku"
    )
    String username,

    @NotBlank(message = "E-mail je obavezan")
    @Email(
        regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$",
        message = "Neispravan format e-maila"
    )
    @Size(max = 255,
          message = "E-mail može imati najviše 255 znakova")
    String email

) {}
