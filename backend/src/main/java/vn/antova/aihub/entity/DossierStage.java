package vn.antova.aihub.entity;

/** Bảy giai đoạn của hồ sơ, đúng thứ tự của STAGES trong frontend/src/lib/dossiers.ts. */
public enum DossierStage {
    DISCOVERED,
    EVALUATING,
    // TODO: chưa có chức năng lập kế hoạch nên chưa hồ sơ nào đạt tới giai đoạn này.
    PLANNING,
    DRAFTING,
    CHECKING,
    // TODO: chưa có chức năng trình duyệt nên chưa hồ sơ nào đạt tới giai đoạn này.
    AWAITING_APPROVAL,
    LOCKED
}
