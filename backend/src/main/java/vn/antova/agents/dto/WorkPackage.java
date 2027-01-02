package vn.antova.agents.dto;

import java.util.List;

/** Gói việc lưu cùng task, ngoài bản nháp. */
public record WorkPackage(
        List<Item> checklist,
        List<Cite> citations,
        List<Question> missing,
        List<Proposal> proposals,
        List<String> notes) {

    public record Item(String text, boolean done, Integer page) {}

    public record Cite(int page, String quote) {}

    public record Question(String question, Integer page) {}

    public record Proposal(String departmentCode, String title, String detail) {}
}
