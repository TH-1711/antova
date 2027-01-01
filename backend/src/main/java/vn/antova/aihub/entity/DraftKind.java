package vn.antova.aihub.entity;

import java.util.List;

/** Đơn dự thầu, năng lực và kinh nghiệm, đề xuất kỹ thuật, nhân sự chủ chốt. Khớp với DraftKind của ai-service. */
public enum DraftKind {
    COVER_LETTER,
    CAPABILITY,
    TECHNICAL,
    PERSONNEL;

    /** Hồ sơ nào cũng phải đủ ba mục này. Nhân sự chủ chốt chỉ có khi đội agent soạn. */
    public static final List<DraftKind> REQUIRED = List.of(COVER_LETTER, CAPABILITY, TECHNICAL);
}
