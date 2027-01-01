package vn.antova.agents.dto;

import java.time.LocalDate;
import java.util.List;
import vn.antova.aihub.dto.BidContext;

/** Dữ liệu gửi dịch vụ AI, khớp WorkPackageRequest trong ai-service/app/work_packages/schemas.py. */
public record WorkPackageInput(
        Agent agent,
        Brief task,
        BidContext context,
        List<Object> lossCases,
        LocalDate closingOn,
        Previous previous,
        List<String> answers,
        List<Department> departments) {

    public record Agent(
            String department,
            String name,
            String description,
            String rules,
            List<String> actions,
            List<String> steps,
            List<String> tools) {}

    public record Brief(String title, String detail, String actionCode) {}

    public record Previous(String content, String note) {}

    public record Department(String code, String name) {}
}
