package vn.antova.aihub.entity;

/** Bảy giai đoạn của hồ sơ, đúng thứ tự của STAGES trong frontend/src/lib/dossiers.ts. */
public enum DossierStage {
    DISCOVERED,
    EVALUATING,
    // TODO: chưa có chức năng lập kế hoạch nên chưa hồ sơ nào đạt tới giai đoạn này.
    PLANNING,
    DRAFTING,
    CHECKING,
    /** Đủ bản nháp của mọi mục, đang chờ người duyệt. */
    AWAITING_APPROVAL,
    LOCKED
}
