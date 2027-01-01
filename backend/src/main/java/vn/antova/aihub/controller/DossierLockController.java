package vn.antova.aihub.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.DossierSealResponse;
import vn.antova.aihub.dto.UnlockRequest;
import vn.antova.aihub.service.DossierArchiveService;
import vn.antova.aihub.service.DossierSealService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.DossierLockResponse;

/** Khóa, mở khóa và tải bộ hồ sơ. Khóa và mở khóa chỉ cho ADMIN, chặn ở SecurityConfig. */
@RestController
@RequestMapping("/api/v1/bids/{bidId}")
public class DossierLockController {

    private final DossierSealService sealService;
    private final DossierArchiveService archiveService;

    public DossierLockController(DossierSealService sealService, DossierArchiveService archiveService) {
        this.sealService = sealService;
        this.archiveService = archiveService;
    }

    @GetMapping("/locks")
    public DataResponse<List<DossierLockResponse>> history(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(sealService.history(CurrentUser.from(jwt), bidId));
    }

    @PostMapping("/locks")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<DossierSealResponse> lock(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(sealService.lock(CurrentUser.from(jwt), bidId));
    }

    @PatchMapping("/locks/{id}")
    public DataResponse<DossierLockResponse> unlock(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID bidId,
            @PathVariable UUID id,
            @Valid @RequestBody UnlockRequest request) {
        return new DataResponse<>(sealService.unlock(CurrentUser.from(jwt), bidId, id, request.reason()));
    }

    /** Ghi thẳng vào response, không dựng cả zip trong bộ nhớ. Một hồ sơ có thể tới 500 MB. */
    @GetMapping("/archive")
    public void archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, HttpServletResponse response)
            throws IOException {
        var user = CurrentUser.from(jwt);
        var archive = archiveService.open(user, bidId);
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(archive.fileName()).build().toString());
        archiveService.write(user, archive, response.getOutputStream());
    }
}
