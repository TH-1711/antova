package vn.antova.aihub.logic;

import static vn.antova.aihub.logic.ThresholdLogic.normalize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityResponse;

/** Chấm yêu cầu bằng quy tắc, so với năng lực công ty. Không chắc thì chua_ro, không bao giờ đoán là đạt. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ScoreLogic {

    private static final String PASSED = "dat";
    private static final String FAILED = "khong_dat";
    private static final String UNCLEAR = "chua_ro";
    private static final String FATAL = "gay_loai";
    private static final String REVENUE = "doanh thu";

    /**
     * Danh sách cho phép: cả tên chỉ gồm các cụm này. Tên khác có chữ "hợp đồng" có thể là vốn, bảo hiểm
     * hay tiền bảo đảm, không phải giá trị hợp đồng đã làm.
     */
    private static final Pattern SIMILAR_CONTRACT = Pattern.compile(
            "(?:\\[mẫu] )?(?:yêu cầu |về |giá trị |quy mô |kinh nghiệm |thực hiện )*hợp đồng tương tự"
                    + "(?: tối thiểu| đã thực hiện| đã hoàn thành)*");

    private final ThresholdLogic thresholdLogic;
    private final RevenueLogic revenueLogic;

    public ScoreLogic(ThresholdLogic thresholdLogic, RevenueLogic revenueLogic) {
        this.thresholdLogic = thresholdLogic;
        this.revenueLogic = revenueLogic;
    }

    /**
     * Chấm các yêu cầu có trong ids, giữ đúng thứ tự.
     *
     * @param latest mọi yêu cầu của lần trích mới nhất. ID nằm ngoài danh sách này thì báo không tìm thấy.
     */
    public ScoreResponse score(
            UUID tenderId,
            List<UUID> ids,
            List<RequirementResponse> latest,
            List<CapabilityResponse> capabilities,
            LocalDate today) {
        var byId = latest.stream().collect(Collectors.toMap(RequirementResponse::id, Function.identity()));
        if (!byId.keySet().containsAll(ids)) {
            throw ApiException.notFound("Không tìm thấy yêu cầu trong lần trích mới nhất của gói này.");
        }
        var chosen = ids.stream().map(byId::get).toList();
        if (!chosen.stream().allMatch(RequirementResponse::confirmed)) {
            throw new ApiException(HttpStatus.CONFLICT, "requirement_not_confirmed",
                    "Có yêu cầu chưa được xác nhận. Xác nhận yêu cầu rồi chấm lại.");
        }
        var usable = capabilities.stream().filter(c -> isUsable(c, today)).toList();
        var results = chosen.stream().map(r -> grade(r, usable, today)).toList();
        boolean allScored = new HashSet<>(ids).containsAll(byId.keySet());
        return new ScoreResponse(tenderId, results, conclude(results, allScored));
    }

    /** Đúng ngày hết hạn thì vẫn còn hiệu lực. */
    private static boolean isUsable(CapabilityResponse c, LocalDate today) {
        return c.amount() != null && (c.expiresOn() == null || !c.expiresOn().isBefore(today));
    }

    private ScoreResponse.Result grade(RequirementResponse r, List<CapabilityResponse> usable, LocalDate today) {
        var threshold = thresholdLogic.read(r.condition());
        if (threshold.isEmpty()) {
            return unclear(r, "Chưa đọc được ngưỡng tiền của điều kiện này, bạn cần tự đối chiếu", List.of());
        }
        if (SIMILAR_CONTRACT.matcher(normalize(r.name())).matches()) {
            return gradeContract(r, threshold.get(), usable);
        }
        if (revenueLogic.isGeneral(r.name())) {
            return gradeRevenue(r, threshold.get(), usable, today);
        }
        return unclear(r, "Chưa biết so yêu cầu này với mục năng lực nào, bạn cần tự đối chiếu", List.of());
    }

    private static ScoreResponse.Result gradeContract(
            RequirementResponse r, BigDecimal threshold, List<CapabilityResponse> usable) {
        return usable.stream()
                .filter(c -> c.kind().equals("CONTRACT"))
                .max(Comparator.comparing(CapabilityResponse::amount))
                .map(c -> RevenueLogic.saysAverage(normalize(r.quote()))
                        ? unclear(r, "Yêu cầu tính bình quân, chưa so được với một hợp đồng", List.of())
                        : compare(r, threshold, c, "Hợp đồng lớn nhất"))
                .orElseGet(() -> unclear(r, "Năng lực công ty chưa có hợp đồng nào còn hiệu lực và có số tiền",
                        List.of("bien_ban_nghiem_thu")));
    }

    private ScoreResponse.Result gradeRevenue(
            RequirementResponse r, BigDecimal threshold, List<CapabilityResponse> usable, LocalDate today) {
        var items = usable.stream()
                .filter(c -> c.kind().equals("FINANCE") && normalize(c.name()).contains(REVENUE))
                .toList();
        if (items.isEmpty()) {
            return unclear(r, "Năng lực công ty chưa có mục doanh thu nào còn hiệu lực và có số tiền",
                    List.of("giay_to_chung_minh"));
        }
        if (items.size() > 1) {
            return unclear(r, "Có nhiều mục doanh thu, chưa biết so với mục nào", List.of());
        }
        var item = items.getFirst();
        return revenueLogic.doubt(r, item.name(), today)
                .map(reason -> unclear(r, reason, List.of()))
                .orElseGet(() -> compare(r, threshold, item, "Doanh thu"));
    }

    private static ScoreResponse.Result compare(
            RequirementResponse r, BigDecimal threshold, CapabilityResponse item, String label) {
        var found = "%s là %s".formatted(label, money(item.amount()));
        var missing = threshold.subtract(item.amount());
        return missing.signum() > 0
                ? result(r, FAILED, "%s, thiếu %s so với yêu cầu".formatted(found, money(missing)), List.of())
                : result(r, PASSED, "%s, đáp ứng yêu cầu".formatted(found), List.of());
    }

    private static String money(BigDecimal amount) {
        return String.format(Locale.forLanguageTag("vi-VN"), "%,d đồng", amount.toBigInteger());
    }

    private static ScoreResponse.Result unclear(RequirementResponse r, String reason, List<String> missingDocs) {
        return result(r, UNCLEAR, reason, missingDocs);
    }

    private static ScoreResponse.Result result(
            RequirementResponse r, String status, String reason, List<String> missingDocs) {
        var severity = status.equals(PASSED) ? null : severityOf(r);
        return new ScoreResponse.Result(r.id(), status, severity, reason, r.page(), missingDocs);
    }

    private static String severityOf(RequirementResponse r) {
        return switch (normalize(r.severity())) {
            case "gây loại" -> FATAL;
            case "cần làm rõ" -> "can_doc_lai";
            default -> null;
        };
    }

    /** Còn yêu cầu chưa chấm, vì chưa xác nhận hoặc không gửi lên, thì chưa thể sẵn sàng. */
    private static String conclude(List<ScoreResponse.Result> results, boolean allScored) {
        if (results.stream().anyMatch(r -> FATAL.equals(r.severity()))) {
            return "chua_nop_duoc";
        }
        boolean allPassed = results.stream().allMatch(r -> r.status().equals(PASSED));
        return allPassed && allScored ? "san_sang_duyet" : "can_bo_sung";
    }
}
