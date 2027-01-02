package vn.antova.forecast.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.PreferenceSignalResponse;
import vn.antova.forecast.service.PreferenceService;

@RestController
@RequestMapping("/api/v1/preference-signals")
public class PreferenceController {

    private final PreferenceService preferenceService;

    public PreferenceController(PreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    /** Những điều hệ thống hiểu từ lý do NO GO và đang đổi thứ hạng. */
    @GetMapping
    public DataResponse<List<PreferenceSignalResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(preferenceService.list(CurrentUser.from(jwt)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        preferenceService.remove(CurrentUser.from(jwt), id);
    }
}
