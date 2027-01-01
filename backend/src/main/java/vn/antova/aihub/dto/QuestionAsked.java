package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

/** Sự kiện service phát ra; job nhận sau khi transaction đã commit. */
public record QuestionAsked(
        UUID questionId, UUID companyId, String text, BidContext context, List<PageData> pages,
        List<Object> lossCases, List<String> caseIds) {}
