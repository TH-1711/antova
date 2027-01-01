package vn.antova.forecast.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.BidFileResponse;
import vn.antova.forecast.service.BidFileService;

/** File hồ sơ dự thầu. ADMIN và STAFF đều dùng được. */
// TODO: file mới chỉ được lưu, bước chấm chưa đọc nội dung. Giao diện đang ghi rõ điều này.
@RestController
@RequestMapping("/api/v1/bids/{bidId}/files")
public class BidFileController {

    private final BidFileService fileService;

    public BidFileController(BidFileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping
    public DataResponse<List<BidFileResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(fileService.list(CurrentUser.from(jwt), bidId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<BidFileResponse> upload(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @RequestParam("file") MultipartFile file)
            throws IOException {
        var saved = fileService.upload(CurrentUser.from(jwt), bidId, file.getOriginalFilename(), file.getBytes());
        return new DataResponse<>(saved);
    }

    /** Luôn tải về chứ không mở trong trình duyệt, vì nội dung do người dùng đưa lên. */
    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> content(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @PathVariable UUID id) {
        var file = fileService.download(CurrentUser.from(jwt), bidId, id);
        var disposition = ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @PathVariable UUID id) {
        fileService.delete(CurrentUser.from(jwt), bidId, id);
    }
}
