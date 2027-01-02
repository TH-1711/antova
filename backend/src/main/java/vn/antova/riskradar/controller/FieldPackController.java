package vn.antova.riskradar.controller;

import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.riskradar.dto.FieldPackResponse;
import vn.antova.riskradar.service.FieldPackService;

@RestController
@RequestMapping("/api/v1/field-packs")
public class FieldPackController {

    private final FieldPackService fieldPackService;

    public FieldPackController(FieldPackService fieldPackService) {
        this.fieldPackService = fieldPackService;
    }

    /** Không có version là bản mới nhất. */
    @GetMapping
    public DataResponse<FieldPackResponse> get(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam @Size(max = 50) String category,
            @RequestParam(required = false) Integer version) {
        return new DataResponse<>(fieldPackService.get(CurrentUser.from(jwt), category, version));
    }
}
