package vn.antova.aihub.dto;

import vn.antova.aihub.entity.Draft;

/** Một bản nháp đã chọn cho một mục, cùng tên file trong zip. */
public record PickedDraft(String path, Draft draft) {}
