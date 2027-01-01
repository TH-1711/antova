package vn.antova.aihub.dto;

/** Một mục HSMT khác bản đã trích trước. status là ADDED, CHANGED hoặc REMOVED. */
public record DocumentChange(String label, int page, String status) {}
