package vn.antova.aihub.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.aihub.dto.DossierManifest;
import vn.antova.aihub.dto.ManifestData;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.entity.Approval;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.aihub.entity.DraftReview;
import vn.antova.aihub.logic.ApprovalLogic;
import vn.antova.aihub.logic.DocumentLogic;
import vn.antova.aihub.logic.DossierScoreLogic;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.text.Hashes;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityFactResponse;
import vn.antova.company.service.CapabilityFactService;
import vn.antova.forecast.service.BidFileService;
import vn.antova.forecast.service.BidService;

/** Lập mã băm của bản nháp và danh sách nội dung hồ sơ, từ dữ liệu đang có. */
@Service
@Transactional(readOnly = true)
public class ManifestService {

    static final String SCORE_PATH = "ket-qua-cham.json";

    private static final Map<DraftKind, String> DRAFT_PATHS = Map.of(
            DraftKind.COVER_LETTER, "ban-nhap/don-du-thau.txt",
            DraftKind.CAPABILITY, "ban-nhap/nang-luc-kinh-nghiem.txt",
            DraftKind.TECHNICAL, "ban-nhap/de-xuat-ky-thuat.txt",
            DraftKind.PERSONNEL, "ban-nhap/nhan-su-chu-chot.txt");

    private final DraftLogic draftLogic;
    private final ApprovalLogic approvalLogic;
    private final DocumentLogic documentLogic;
    private final ExtractionLogic extractionLogic;
    private final DossierScoreLogic scoreLogic;
    private final BidService bidService;
    private final BidFileService fileService;
    private final CapabilityFactService factService;
    private final DossierService dossierService;
    private final JsonMapper mapper;
    private final ItemEntryService itemEntries;

    public ManifestService(
            DraftLogic draftLogic,
            ApprovalLogic approvalLogic,
            DocumentLogic documentLogic,
            ExtractionLogic extractionLogic,
            DossierScoreLogic scoreLogic,
            BidService bidService,
            BidFileService fileService,
            CapabilityFactService factService,
            DossierService dossierService,
            JsonMapper mapper,
            ItemEntryService itemEntries) {
        this.draftLogic = draftLogic;
        this.approvalLogic = approvalLogic;
        this.documentLogic = documentLogic;
        this.extractionLogic = extractionLogic;
        this.scoreLogic = scoreLogic;
        this.bidService = bidService;
        this.fileService = fileService;
        this.factService = factService;
        this.dossierService = dossierService;
        this.mapper = mapper;
        this.itemEntries = itemEntries;
    }

    /** Mã băm của một bản nháp gồm cả HSMT, nên nạp HSMT khác thì lần duyệt cũ hết hiệu lực. */
    public String draftHash(CurrentUser user, Draft draft) {
        var tenderId = bidService.get(user, draft.getBidId()).tender().id();
        return Hashes.sha256(draft.getContent() + "\0" + documentHash(user, tenderId));
    }

    /** Mã băm của kế hoạch soạn: HSMT, yêu cầu, các mục sẽ soạn và yêu cầu chưa đạt. */
    public String planHash(CurrentUser user, UUID bidId) {
        var tenderId = bidService.get(user, bidId).tender().id();
        var plan = new ManifestData.Plan(
                documentHash(user, tenderId), requirementsHash(user, tenderId),
                DraftKind.REQUIRED, unmetIds(user, bidId));
        return Hashes.sha256(mapper.writeValueAsString(plan));
    }

    /** Danh sách dạng JSON. Còn mục chưa duyệt hoặc cổng 2 chưa duyệt thì 409. */
    public String manifest(CurrentUser user, UUID bidId) {
        return compose(user, bidId);
    }

    /** Trống khi hồ sơ chưa đủ để duyệt. Không ném lỗi, để không hủy transaction của người gọi. */
    public Optional<String> manifestIfReady(CurrentUser user, UUID bidId) {
        try {
            return Optional.of(compose(user, bidId));
        } catch (ApiException e) {
            return Optional.empty();
        }
    }

    /** Nội dung file kết quả chấm. Trống khi hồ sơ chưa được chấm. */
    public Optional<byte[]> scoreFile(CurrentUser user, UUID bidId) {
        if (!scoreLogic.isScored(user.companyId(), bidId)) {
            return Optional.empty();
        }
        var score = scoreLogic.get(user.companyId(), bidId);
        var checks = scoreLogic.checks(user.companyId(), bidId).stream()
                .map(c -> new ManifestData.Check(c.getRequirementId(), c.getStatus(), c.getSeverity(), c.getReason(),
                        c.getPage(), c.getMissingDocs()))
                .toList();
        return Optional.of(mapper.writeValueAsBytes(new ManifestData.ScoreFile(score.getConclusion(), score.getScoredAt(), checks)));
    }

    private String compose(CurrentUser user, UUID bidId) {
        var tenderId = bidService.get(user, bidId).tender().id();
        var entries = new ArrayList<>(draftEntries(user, bidId));
        scoreFile(user, bidId).ifPresent(
                json -> entries.add(new DossierManifest.Entry(SCORE_PATH, Hashes.sha256(json), null, null, null)));
        fileService.hashes(user, bidId).forEach(f -> entries.add(
                new DossierManifest.Entry("tep-dinh-kem/" + f.fileName(), f.sha256(), null, null, f.id())));
        var manifest = new DossierManifest(
                documentHash(user, tenderId), requirementsHash(user, tenderId), capabilityHash(user),
                planApprovalId(user, bidId), entries);
        return mapper.writeValueAsString(manifest);
    }

    /** Lần duyệt cổng 2 còn hiệu lực. ID nằm trong danh sách, nên duyệt lại cổng 2 thì phải duyệt lại cổng 4. */
    private UUID planApprovalId(CurrentUser user, UUID bidId) {
        var hash = planHash(user, bidId);
        return approvalLogic.latestOfGate(user.companyId(), bidId, Approval.PLAN_GATE)
                .filter(a -> a.getContentHash().equals(hash))
                .map(Approval::getId)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "plan_not_approved",
                        "Kế hoạch soạn chưa được duyệt hoặc đã đổi. Duyệt cổng 2 rồi thử lại."));
    }

    /** null là chưa chấm hoặc điểm đã cũ, khác với không còn yêu cầu nào chưa đạt. */
    private List<String> unmetIds(CurrentUser user, UUID bidId) {
        if (!scoreLogic.isScored(user.companyId(), bidId)) {
            return null;
        }
        var score = dossierService.score(user, bidId);
        return score.stale() ? null : score.results().stream()
                .filter(row -> !"dat".equals(row.status()))
                .map(ScoreResponse.Row::requirementId)
                .sorted()
                .toList();
    }

    private List<DossierManifest.Entry> draftEntries(CurrentUser user, UUID bidId) {
        if (draftLogic.findRunning(user.companyId(), bidId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "draft_running", "AI đang soạn một mục. Chờ xong rồi thử lại.");
        }
        var items = itemEntries.drafts(user, bidId);
        if (items.isPresent()) {
            return items.get().stream().map(p -> entry(user, bidId, p.path(), p.draft())).toList();
        }
        // Mục không bắt buộc mà đã soạn thì cũng phải được duyệt, để không bị bỏ khỏi hồ sơ mà không ai biết.
        return Arrays.stream(DraftKind.values())
                .filter(kind -> DraftKind.REQUIRED.contains(kind)
                        || draftLogic.latestDone(user.companyId(), bidId, kind).isPresent())
                .map(kind -> draftEntry(user, bidId, kind))
                .toList();
    }

    private DossierManifest.Entry draftEntry(CurrentUser user, UUID bidId, DraftKind kind) {
        var draft = draftLogic.latestDone(user.companyId(), bidId, kind)
                .filter(d -> d.getReview() == DraftReview.APPROVED)
                .orElseThrow(ManifestService::notApproved);
        return entry(user, bidId, DRAFT_PATHS.get(kind), draft);
    }

    private DossierManifest.Entry entry(CurrentUser user, UUID bidId, String path, Draft draft) {
        var hash = draftHash(user, draft);
        var approval = approvalLogic.latestOfDraft(user.companyId(), bidId, draft.getId())
                .filter(a -> a.getContentHash().equals(hash))
                .orElseThrow(ManifestService::notApproved);
        return new DossierManifest.Entry(
                path, Hashes.sha256(draft.getContent()), draft.getId(), approval.getId(), null);
    }

    private String documentHash(CurrentUser user, UUID tenderId) {
        return documentLogic.find(user.companyId(), tenderId).map(d -> Hashes.sha256(d.getContent())).orElse("");
    }

    private String requirementsHash(CurrentUser user, UUID tenderId) {
        var rows = extractionLogic.latestRequirements(user.companyId(), tenderId).stream()
                .map(r -> mapper.writeValueAsString(new ManifestData.Rule(
                        r.getId(), r.getName(), r.getCondition(), r.getPageNumber(), r.isConfirmed())))
                .sorted()
                .toList();
        return Hashes.sha256(String.join("\n", rows));
    }

    private String capabilityHash(CurrentUser user) {
        var rows = factService.list(user).stream()
                .filter(CapabilityFactResponse::confirmed)
                .sorted(Comparator.comparing(CapabilityFactResponse::id))
                .map(f -> mapper.writeValueAsString(
                        new ManifestData.Fact(f.field(), f.value(), f.unit(), f.expiresOn(), f.missingDocs())))
                .toList();
        return Hashes.sha256(String.join("\n", rows));
    }

    private static ApiException notApproved() {
        return new ApiException(HttpStatus.CONFLICT, "draft_not_approved",
                "Còn mục chưa có bản nháp được duyệt. Duyệt đủ các mục rồi thử lại.");
    }
}
