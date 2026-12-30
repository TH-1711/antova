package vn.antova.aihub.dto;

/** Một trang HSMT đã nạp. pageCount là số trang có chữ, nên page có thể lớn hơn pageCount. */
public record DocumentPageResponse(int page, String text, int pageCount) {}
