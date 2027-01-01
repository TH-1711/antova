package vn.antova.forecast.controller;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.DeadlineReminderResponse;
import vn.antova.forecast.dto.ReminderRunResponse;
import vn.antova.forecast.service.DeadlineReminderService;

/** Cron trong data-pipeline gọi /runs bằng khóa máy, xem ImportSecurityConfig. Người dùng đọc lời nhắc của công ty mình. */
@RestController
@RequestMapping("/api/v1/deadline-reminders")
public class DeadlineReminderController {

    private final DeadlineReminderService service;

    public DeadlineReminderController(DeadlineReminderService service) {
        this.service = service;
    }

    @PostMapping("/runs")
    public DataResponse<ReminderRunResponse> run() {
        return new DataResponse<>(service.run());
    }

    @GetMapping
    public DataResponse<List<DeadlineReminderResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(service.list(CurrentUser.from(jwt)));
    }
}
