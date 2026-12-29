package vn.antova.common.web;

import java.util.List;
import org.springframework.data.domain.Page;

/** Vỏ chung của danh sách có phân trang. Trang bắt đầu từ 1. */
public record PageResponse<T>(List<T> data, Meta meta) {

    public record Meta(int page, int perPage, long total, int totalPages) {}

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                new Meta(page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages()));
    }
}
