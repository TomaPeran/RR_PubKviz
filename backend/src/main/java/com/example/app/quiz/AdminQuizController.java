package com.example.app.quiz;

import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Svi kvizovi u sustavu; vidi ih samo administrator. */
@RestController
@RequireRole(Role.ADMINISTRATOR)
public class AdminQuizController {

    private final AdminQuizService service;

    public AdminQuizController(AdminQuizService service) {
        this.service = service;
    }

    /** Npr. /api/admin/quizzes?status=in_progress; bez parametra vraća sve kvizove. */
    @GetMapping("/api/admin/quizzes")
    public List<AdminQuizResponse> all(@RequestParam(required = false) String status) {
        return service.all(status);
    }
}
