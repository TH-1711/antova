package vn.antova.common.web;

/** Vỏ chung của response thành công: {"data": ...}. */
public record DataResponse<T>(T data) {}
