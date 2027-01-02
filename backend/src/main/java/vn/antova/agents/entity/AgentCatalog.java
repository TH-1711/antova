package vn.antova.agents.entity;

import java.util.List;

/** Những gì Agent Builder cho chọn. Frontend giữ nhãn tiếng Việt của cùng các mã này trong lib/agentHub.ts. */
public final class AgentCatalog {

    public static final List<String> ICONS =
            List.of("shield", "money", "award", "truck", "users", "wrench", "pen", "calendar", "bot", "book");
    /** A10 (giá) làm tay, A11 và A12 thuộc Bid Manager, nên không giao cho agent. */
    public static final List<String> ACTIONS = List.of("A02", "A03", "A04", "A05", "A06", "A07", "A08", "A09");
    public static final List<String> DATA_SCOPES = List.of("CAPABILITY", "TENDER_DOCUMENT", "LOSS_CASES", "KNOWLEDGE");
    public static final List<String> TOOLS = List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "RANK_CONTRACTS",
            "FIND_LOSS_CASES", "ASK_DOCUMENT", "PROPOSE_TASK", "SEND_MAIL");
    /** Tự soi và nộp duyệt bị khóa nên không nằm trong danh sách tùy chọn. */
    public static final List<String> STEPS = List.of(
            "READ_REQUIREMENTS", "SEARCH_STORE", "USE_TOOLS", "ASK_IF_MISSING", "PROPOSE_DELEGATION", "DRAFT");

    private AgentCatalog() {}
}
