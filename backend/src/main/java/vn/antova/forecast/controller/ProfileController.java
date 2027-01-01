package vn.antova.forecast.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.company.dto.TasteProfileData;
import vn.antova.forecast.service.TasteFilterService;

/** Khẩu vị gói thầu của công ty. Nằm ở forecast vì lưu khẩu vị phải tính lại lý do loại. */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final TasteFilterService tasteFilterService;

    public ProfileController(TasteFilterService tasteFilterService) {
        this.tasteFilterService = tasteFilterService;
    }

    @GetMapping
    public DataResponse<TasteProfileData> get(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(tasteFilterService.profile(CurrentUser.from(jwt).companyId()));
    }

    @PutMapping
    public DataResponse<TasteProfileData> put(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TasteProfileData body) {
        return new DataResponse<>(tasteFilterService.save(CurrentUser.from(jwt).companyId(), body));
    }
}
