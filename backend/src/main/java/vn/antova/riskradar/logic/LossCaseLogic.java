package vn.antova.riskradar.logic;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.dto.LossCaseRequest;
import vn.antova.riskradar.dto.LossMatch;
import vn.antova.riskradar.dto.LostBid;
import vn.antova.riskradar.dto.MatchedBy;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.entity.LossCause;
import vn.antova.riskradar.entity.LossSource;
import vn.antova.riskradar.entity.LostRequirement;
import vn.antova.riskradar.repo.LossCaseRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class LossCaseLogic {

    /** Số ca tối đa gửi cho AI trong một lần quét hoặc một câu hỏi. */
    private static final int MAX_FOR_SCAN = 30;
    /** Số ca đem so trước khi chọn. Lớn hơn nhiều so với số ca một công ty có thể tự ghi. */
    private static final int MAX_COMPARED = 500;
    /** Chỉ số dành cho yêu cầu không xếp được vào loại nào, nên trùng nhau không có nghĩa là giống nhau. */
    private static final String UNSORTED_METRIC = "other";
    /** Danh sách rỗng trong câu IN không chạy giống nhau ở mọi database, nên thêm một giá trị không bao giờ có. */
    private static final String NOTHING = "";

    private final LossCaseRepo lossCaseRepo;

    public LossCaseLogic(LossCaseRepo lossCaseRepo) {
        this.lossCaseRepo = lossCaseRepo;
    }

    public Page<LossCase> list(UUID companyId, int page, int perPage) {
        return lossCaseRepo.findVisible(companyId, "", PageRequest.of(page - 1, perPage));
    }

    public Page<LossCase> listByBid(UUID companyId, UUID bidId, int page, int perPage) {
        return lossCaseRepo.findByCompanyIdAndBidIdOrderByCreatedAtDescIdAsc(
                companyId, bidId, PageRequest.of(page - 1, perPage));
    }

    /** Mọi ca công ty được thấy, cùng lĩnh vực trước. lostBids là các gói hiện vẫn ở trạng thái trượt. */
    public List<LossCase> everyCase(UUID companyId, String category, Set<UUID> lostBids) {
        return lossCaseRepo.findVisible(companyId, category, PageRequest.of(0, MAX_FOR_SCAN)).stream()
                .filter(c -> isStillLost(c, lostBids))
                .toList();
    }

    /** Ca cũ mà gói có các yêu cầu này có thể lặp lại, chắc nhất ở trên. */
    public List<LossMatch> match(
            UUID companyId, String category, List<RequirementResponse> requirements, Set<UUID> lostBids) {
        var metrics = namesOf(requirements.stream().map(RequirementResponse::metric).filter(LossCaseLogic::isSorted));
        var groups = namesOf(requirements.stream().map(RequirementResponse::group).filter(Objects::nonNull));
        boolean grouped = groups.size() > 1;
        var found = lossCaseRepo.findRelated(
                companyId, category, metrics, groups, grouped, PageRequest.of(0, MAX_COMPARED)).stream()
                .filter(c -> isStillLost(c, lostBids))
                .map(c -> match(c, requirements))
                .toList();
        return shareOut(found);
    }

    private static List<String> namesOf(Stream<String> names) {
        return Stream.concat(Stream.of(NOTHING), names).distinct().toList();
    }

    /** Gói được ghi nhầm là trượt rồi lùi lại thì bài học của nó không còn đúng. Ca không theo gói thì luôn tính. */
    private static boolean isStillLost(LossCase c, Set<UUID> lostBids) {
        return c.getBidId() == null || lostBids.contains(c.getBidId());
    }

    /**
     * Giữ tối đa MAX_FOR_SCAN ca, chia lượt giữa các chỉ số và các nhóm. Nếu chỉ lấy từ trên xuống thì một chỉ số có
     * nhiều ca sẽ đẩy mất ca duy nhất của chỉ số khác.
     */
    private static List<LossMatch> shareOut(List<LossMatch> found) {
        var taken = new HashMap<String, Integer>();
        var turns = new HashMap<LossMatch, Integer>();
        found.forEach(match -> turns.put(match, taken.merge(match.kind(), 1, Integer::sum)));
        return found.stream()
                .sorted(Comparator.<LossMatch>comparingInt(turns::get).thenComparing(LossMatch::by))
                .limit(MAX_FOR_SCAN)
                .sorted(Comparator.comparing(LossMatch::by))
                .toList();
    }

    /** "Tương tự" là cùng lĩnh vực. Lĩnh vực chưa có ca thì không có dòng. */
    public List<LossCaseCount> countByCategory(UUID companyId) {
        return lossCaseRepo.countByCategory(companyId);
    }

    /** Ca riêng của công ty khác cũng báo không tìm thấy. */
    public LossCase visible(UUID companyId, UUID id) {
        return lossCaseRepo.findVisibleByIds(companyId, List.of(id)).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy ca trượt."));
    }

    /** bid trống với ca nhập tay không theo gói nào. */
    public LossCase create(UUID companyId, LossCaseRequest r, LostBid bid) {
        var lossCase = new LossCase(
                companyId, r.title().strip(), r.category().strip(), r.reason().strip(), r.lesson().strip(),
                Instant.now());
        if (bid != null) {
            explain(lossCase, r, bid);
        }
        return lossCaseRepo.save(lossCase);
    }

    /** Ca dùng chung cũng báo không tìm thấy, vì công ty không có quyền xóa. */
    public void delete(UUID companyId, UUID id) {
        lossCaseRepo.delete(lossCaseRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy ca trượt của công ty bạn.")));
    }

    private void explain(LossCase lossCase, LossCaseRequest r, LostBid bid) {
        if (!bid.lost()) {
            throw new ApiException(HttpStatus.CONFLICT, "bid_not_lost",
                    "Gói này chưa ở trạng thái Trượt thầu. Ghi kết quả trượt rồi thêm lý do.");
        }
        var cause = parseCause(r.cause());
        var requirement = cause == LossCause.PRICE ? null : lostRequirement(r, bid);
        requireNew(lossCase.getCompanyId(), bid.id(), requirement);
        var source = r.source() == null ? null
                : new LossSource(r.source().document().strip(), r.source().page(), r.source().quote().strip());
        lossCase.explain(bid.id(), requirement, cause, Boolean.TRUE.equals(r.missedClarification()), source);
    }

    /** Một yêu cầu của một gói chỉ ghi một ca. Người gọi đã khóa dòng bid, nên hai lần bấm không chen nhau. */
    private void requireNew(UUID companyId, UUID bidId, LostRequirement requirement) {
        boolean recorded = lossCaseRepo.findByCompanyIdAndBidId(companyId, bidId).stream()
                .map(LossCase::getRequirement)
                .anyMatch(other -> isSame(other, requirement));
        if (recorded) {
            throw new ApiException(HttpStatus.CONFLICT, "loss_case_exists",
                    "Lý do này đã được ghi cho gói. Xóa ca cũ nếu bạn muốn ghi lại.");
        }
    }

    private static boolean isSame(LostRequirement a, LostRequirement b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.name().equals(b.name()) && Objects.equals(a.page(), b.page()) && Objects.equals(a.quote(), b.quote());
    }

    private static LostRequirement lostRequirement(LossCaseRequest r, LostBid bid) {
        var chosen = bid.requirement();
        if (chosen != null) {
            return new LostRequirement(chosen.name(), chosen.condition(), chosen.group(), chosen.metric(),
                    chosen.page(), chosen.quote(), bid.scoredAs());
        }
        if (r.requirementName() == null || r.requirementName().isBlank() || r.requirementGroup() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "requirement_missing",
                    "Chọn yêu cầu bị trượt, hoặc nhập tên và nhóm của yêu cầu đó.");
        }
        return new LostRequirement(r.requirementName().strip(), null, r.requirementGroup(), null, null, null, null);
    }

    private static LossCause parseCause(String cause) {
        try {
            return LossCause.valueOf(String.valueOf(cause));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_cause", "Chọn vì sao gói này trượt.");
        }
    }

    private static LossMatch match(LossCase c, List<RequirementResponse> requirements) {
        var lost = c.getRequirement();
        if (lost == null) {
            return new LossMatch(c, MatchedBy.TEXT, List.of());
        }
        var sameMetric = idsOf(requirements, r -> isSorted(lost.metric()) && lost.metric().equals(r.metric()));
        if (!sameMetric.isEmpty()) {
            return new LossMatch(c, MatchedBy.METRIC, sameMetric);
        }
        var sameGroup = idsOf(requirements, r -> lost.group() != null && lost.group().equals(r.group()));
        return new LossMatch(c, sameGroup.isEmpty() ? MatchedBy.TEXT : MatchedBy.GROUP, sameGroup);
    }

    private static List<UUID> idsOf(List<RequirementResponse> requirements, Predicate<RequirementResponse> wanted) {
        return requirements.stream().filter(wanted).map(RequirementResponse::id).toList();
    }

    private static boolean isSorted(String metric) {
        return metric != null && !UNSORTED_METRIC.equals(metric);
    }
}
