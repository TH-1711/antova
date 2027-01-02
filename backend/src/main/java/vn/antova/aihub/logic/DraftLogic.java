package vn.antova.aihub.logic;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.BidContext;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.entity.Citation;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.aihub.entity.DraftReview;
import vn.antova.aihub.repo.CitationRepo;
import vn.antova.aihub.repo.DraftRepo;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRunLogic;
import vn.antova.common.persistence.RunStatus;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DraftLogic extends BidRunLogic<Draft> {

    /** Độ dài cột content. Agent viết dưới 700 từ, nên bản dài hơn mức này là bản hỏng, không lưu. */
    private static final int MAX_CONTENT = 20_000;

    private final DraftRepo draftRepo;
    private final CitationRepo citationRepo;

    public DraftLogic(DraftRepo draftRepo, CitationRepo citationRepo) {
        super(draftRepo);
        this.draftRepo = draftRepo;
        this.citationRepo = citationRepo;
    }

    /** Bản đã soạn xong mới nhất của một mục. */
    public Optional<Draft> latestDone(UUID companyId, UUID bidId, DraftKind kind) {
        return draftRepo.findFirstByCompanyIdAndBidIdAndKindAndStatusOrderByCreatedAtDescIdDesc(
                companyId, bidId, kind, RunStatus.DONE);
    }

    public Optional<Draft> latestOfItem(UUID companyId, UUID bidId, UUID itemId) {
        return draftRepo.findFirstByCompanyIdAndBidIdAndDossierItemIdAndStatusOrderByCreatedAtDescIdDesc(
                companyId, bidId, itemId, RunStatus.DONE);
    }

    /** Không còn task nào soạn mục này thì các bản của nó rời khỏi mục. */
    public void clearItem(UUID companyId, UUID bidId, UUID itemId) {
        draftRepo.findByCompanyIdAndBidIdAndDossierItemId(companyId, bidId, itemId).forEach(d -> d.place(null));
    }

    /** Bản nháp nào cũng phải dẫn về yêu cầu của HSMT, nên chưa trích yêu cầu thì chưa soạn được. */
    public Draft start(UUID companyId, UUID bidId, String kind, BidContext context) {
        if (context.requirements().isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_requirements",
                    "Gói này chưa có yêu cầu nào. Mở gói thầu, bấm Trích yêu cầu rồi quay lại.");
        }
        return insert(new Draft(companyId, bidId, parseKind(kind), Instant.now()));
    }

    public void complete(UUID id, AiMode mode, String content, List<CitationData> citations) {
        var draft = findPending(id).orElse(null);
        if (draft == null) {
            return;
        }
        if (citations.isEmpty() || !citations.stream().allMatch(CitationData::hasSource)) {
            draft.fail("AI trả bản nháp thiếu căn cứ.");
            return;
        }
        citationRepo.saveAll(citations.stream().map(c -> Citation.ofDraft(id, c.page(), c.quote())).toList());
        draft.complete(mode, content);
    }

    /**
     * Lưu phần hồ sơ người dùng đã duyệt trong một phiên agent, mỗi phiên mỗi mục một lần. Gọi lại nhiều lần
     * không tạo bản thứ hai, nên lần đọc phiên sau lưu bù được khi lần trước hỏng giữa chừng.
     */
    public void saveApproved(
            UUID companyId, UUID bidId, UUID sessionId, String kind, AiMode mode, String content,
            List<CitationData> citations) {
        var section = parseKind(kind);
        if (content == null || content.length() > MAX_CONTENT || draftRepo.existsByAgentSessionIdAndKind(sessionId, section)) {
            return;
        }
        var draft = insert(Draft.approvedInSession(companyId, bidId, sessionId, section, mode, content, Instant.now()));
        citationRepo.saveAll(citations.stream().filter(CitationData::hasSource)
                .map(c -> Citation.ofDraft(draft.getId(), c.page(), c.quote())).toList());
    }

    public Draft review(UUID companyId, UUID id, boolean approved, String note) {
        var draft = get(companyId, id);
        if (draft.getStatus() != RunStatus.DONE) {
            throw new ApiException(HttpStatus.CONFLICT, "draft_not_ready", "Bản nháp này chưa soạn xong.");
        }
        draft.review(approved ? DraftReview.APPROVED : DraftReview.REJECTED, note == null ? "" : note.strip());
        return draft;
    }

    /** Lấy một lần cho nhiều bản nháp, gom theo ID của bản nháp. */
    public Map<UUID, List<Citation>> citationsOf(Collection<UUID> draftIds) {
        return citationRepo.findByDraftIdInOrderByPageNumberAscIdAsc(draftIds).stream()
                .collect(Collectors.groupingBy(Citation::getDraftId));
    }

    private static DraftKind parseKind(String kind) {
        try {
            return DraftKind.valueOf(kind);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_kind", "Mục hồ sơ không hợp lệ.");
        }
    }
}
