package vn.antova.forecast.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.TenderImportRequest;
import vn.antova.forecast.dto.TenderImportResponse;
import vn.antova.forecast.service.TenderImportService;

/** Chỉ cụm dữ liệu gọi, bằng khóa máy. Xem ImportSecurityConfig. */
@RestController
@RequestMapping("/api/v1/tender-imports")
public class TenderImportController {

    private final TenderImportService tenderImportService;

    public TenderImportController(TenderImportService tenderImportService) {
        this.tenderImportService = tenderImportService;
    }

    @PostMapping
    public DataResponse<TenderImportResponse> importAll(@Valid @RequestBody TenderImportRequest request) {
        return new DataResponse<>(tenderImportService.importAll(request.tenders()));
    }
}
