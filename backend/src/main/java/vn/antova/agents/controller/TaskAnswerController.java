package vn.antova.agents.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.service.TaskAnswerService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.BidFileContent;

/** Trả lời kèm file PDF hoặc TXT. Đọc chữ trong PDF ngoài transaction. */
@RestController
@RequestMapping("/api/v1/tasks/{id}")
public class TaskAnswerController {

    private final TaskAnswerService answerService;
    private final AiClient aiClient;

    public TaskAnswerController(TaskAnswerService answerService, AiClient aiClient) {
        this.answerService = answerService;
        this.aiClient = aiClient;
    }

    @PostMapping("/answers")
    public DataResponse<TaskResponse> answer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam(defaultValue = "") String content, @RequestParam("file") MultipartFile file)
            throws IOException {
        var user = CurrentUser.from(jwt);
        if (content.length() > 3500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "content_too_long", "Câu trả lời tối đa 3500 ký tự.");
        }
        answerService.requireCanAnswer(user, id);
        var name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        var bytes = file.getBytes();
        var upload = new BidFileContent(name, file.getContentType(), bytes);
        return new DataResponse<>(answerService.answer(user, id, content, upload, textOf(name, bytes)));
    }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<byte[]> file(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @PathVariable UUID fileId) {
        var file = answerService.file(CurrentUser.from(jwt), id, fileId);
        var disposition = ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }

    /** Trang không đọc được thì nói rõ ngay trong nội dung. */
    private String textOf(String name, byte[] bytes) {
        var lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".txt")) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        if (!lower.endsWith(".pdf")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "file_type_not_allowed", "Chỉ nhận file PDF hoặc TXT.");
        }
        var pages = aiClient.readPdf(bytes);
        var text = pages.pages().stream().map(AiClient.PdfText::text).collect(Collectors.joining("\n"));
        if (pages.unreadPages().isEmpty()) {
            return text;
        }
        var unread = pages.unreadPages().stream().map(p -> String.valueOf(p.page())).collect(Collectors.joining(", "));
        return "Không đọc được trang: " + unread + ".\n" + text;
    }
}
