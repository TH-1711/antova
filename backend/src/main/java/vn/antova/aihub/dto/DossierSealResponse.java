package vn.antova.aihub.dto;

import java.util.List;
import vn.antova.forecast.dto.DossierLockResponse;

/** Khóa vẫn thành công khi có warnings, người dùng tự quyết có mở lại hay không. */
public record DossierSealResponse(DossierLockResponse lock, List<String> warnings) {}
