package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.antova.aihub.dto.DossierItemRequest;
import vn.antova.aihub.dto.DossierItemResponse;
import vn.antova.aihub.service.DossierItemService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/bids/{bidId}/dossier-items")
public class DossierItemController {

    private final DossierItemService itemService;

    public DossierItemController(DossierItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public DataResponse<List<DossierItemResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(itemService.list(CurrentUser.from(jwt), bidId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<List<DossierItemResponse>> add(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody DossierItemRequest request) {
        return new DataResponse<>(itemService.add(CurrentUser.from(jwt), bidId, request));
    }

    @PatchMapping("/{id}")
    public DataResponse<List<DossierItemResponse>> update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @PathVariable UUID id, @Valid @RequestBody DossierItemRequest request) {
        return new DataResponse<>(itemService.update(CurrentUser.from(jwt), bidId, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @PathVariable UUID id,
            @RequestParam(defaultValue = "") String reason) {
        itemService.remove(CurrentUser.from(jwt), bidId, id, reason);
    }

    @PostMapping("/{id}/files")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<List<DossierItemResponse>> attach(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @PathVariable UUID id, @RequestParam("file") MultipartFile file) throws IOException {
        return new DataResponse<>(itemService.attach(
                CurrentUser.from(jwt), bidId, id, file.getOriginalFilename(), file.getBytes()));
    }
}
