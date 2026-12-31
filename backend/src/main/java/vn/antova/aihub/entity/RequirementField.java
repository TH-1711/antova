package vn.antova.aihub.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * Loại yêu cầu, danh sách đóng. Có loại thì thuộc bộ quy tắc chấm, trống thì thuộc bộ LLM.
 * Mã khớp với schemas.py của ai-service và requirementFields.ts của frontend, test_requirement_field.py so cả ba.
 */
public enum RequirementField {
    BID_SECURITY_AMOUNT("bid_security.amount", false),
    BID_SECURITY_DAYS("bid_security.days", false),
    BID_VALIDITY_DAYS("bid.validity_days", false),
    BID_ALTERNATIVE_PROPOSAL("bid.alternative_proposal", false),
    DOC_BUSINESS_REGISTRATION("doc.business_registration", false),
    DOC_DELIVERY_SCHEDULE("doc.delivery_schedule", false),
    DOC_TECH_STATEMENT("doc.tech_statement", true),
    DOC_TECHNICAL_EVIDENCE("doc.technical_evidence", true),
    COMPANY_REVENUE("company.revenue", false),
    COMPANY_SIMILAR_CONTRACT_AMOUNT("company.similar_contract_amount", false);

    private final String code;
    private final boolean needsReading;

    RequirementField(String code, boolean needsReading) {
        this.code = code;
        this.needsReading = needsReading;
    }

    /** Mã dùng trong JSON, giống seed/dap_an.json. */
    public String code() {
        return code;
    }

    /** Phải đọc nội dung giấy tờ, có file thôi thì chưa tính là đạt. */
    public boolean needsReading() {
        return needsReading;
    }

    /** Rỗng khi mã trống hoặc nằm ngoài danh sách. */
    public static Optional<RequirementField> find(String code) {
        return Arrays.stream(values()).filter(f -> f.code.equals(code)).findFirst();
    }

    /** null khi chưa phân loại. */
    public static String codeOf(RequirementField field) {
        return field == null ? null : field.code;
    }
}
