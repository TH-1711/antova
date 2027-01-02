package vn.antova.agents.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.service.MemberService;
import vn.antova.agents.dto.DocumentRequest;
import vn.antova.agents.dto.DocumentResponse;
import vn.antova.agents.dto.SharedDocumentResponse;
import vn.antova.agents.entity.DepartmentDocument;
import vn.antova.agents.logic.AgentLogic;
import vn.antova.agents.logic.KnowledgeLogic;
import vn.antova.common.web.ApiException;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.DepartmentService;

/** Kho nghiệp vụ của phòng. Chỉ người trong phòng và Bid Manager đọc được danh sách này. */
@Service
@Transactional
public class KnowledgeService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final KnowledgeLogic knowledgeLogic;
    private final AgentLogic agentLogic;
    private final MemberService memberService;
    private final DepartmentService departmentService;

    public KnowledgeService(KnowledgeLogic knowledgeLogic, AgentLogic agentLogic, MemberService memberService,
            DepartmentService departmentService) {
        this.knowledgeLogic = knowledgeLogic;
        this.agentLogic = agentLogic;
        this.memberService = memberService;
        this.departmentService = departmentService;
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(CurrentUser current, UUID departmentId) {
        var me = requireMember(current, departmentId);
        var manage = canManage(me, departmentId);
        return knowledgeLogic.list(current.companyId(), departmentId).stream()
                .map(d -> toResponse(d, manage))
                .toList();
    }

    public DocumentResponse add(CurrentUser current, UUID departmentId, DocumentRequest request) {
        var me = requireMember(current, departmentId);
        var document = knowledgeLogic.add(current.companyId(), departmentId, current.userId(),
                request.title().strip(), request.content().strip(), request.expiresOn());
        return toResponse(document, canManage(me, departmentId));
    }

    public DocumentResponse approve(CurrentUser current, UUID id) {
        var document = managed(current, id);
        knowledgeLogic.approve(current.companyId(), document, memberService.current(current).fullName());
        return toResponse(document, true);
    }

    public DocumentResponse retire(CurrentUser current, UUID id) {
        var document = managed(current, id);
        document.retire();
        return toResponse(document, true);
    }

    public DocumentResponse share(CurrentUser current, UUID id, boolean shared) {
        var document = managed(current, id);
        knowledgeLogic.share(document, shared);
        return toResponse(document, true);
    }

    /** Ai trong công ty cũng xem được agent của phòng đang trả lời dựa trên tài liệu nào. */
    @Transactional(readOnly = true)
    public List<SharedDocumentResponse> shared(CurrentUser current, UUID departmentId) {
        departmentService.get(current, departmentId);
        return knowledgeLogic.usable(current.companyId(), departmentId, LocalDate.now(ZONE)).stream()
                .map(d -> new SharedDocumentResponse(d.getTitle(), d.getVersion(), d.getExpiresOn()))
                .toList();
    }

    /** Người ngoài phòng nhận 404, để không lộ là phòng có tài liệu gì. */
    private MemberResponse requireMember(CurrentUser current, UUID departmentId) {
        departmentService.get(current, departmentId);
        var me = memberService.current(current);
        if (!me.admin() && !departmentId.equals(me.departmentId())) {
            throw ApiException.notFound("Không tìm thấy tài liệu.");
        }
        return me;
    }

    private DepartmentDocument managed(CurrentUser current, UUID id) {
        var document = knowledgeLogic.get(id, current.companyId());
        var me = requireMember(current, document.getDepartmentId());
        if (!canManage(me, document.getDepartmentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Chỉ trưởng phòng mới duyệt được tài liệu.");
        }
        return document;
    }

    private boolean canManage(MemberResponse me, UUID departmentId) {
        return agentLogic.canEdit(me.admin(), me.lead(), me.departmentId(), departmentId);
    }

    private static DocumentResponse toResponse(DepartmentDocument d, boolean canManage) {
        var expired = d.getExpiresOn() != null && d.getExpiresOn().isBefore(LocalDate.now(ZONE));
        return new DocumentResponse(d.getId(), d.getDepartmentId(), d.getTitle(), d.getVersion(), d.getContent(),
                d.getStatus().name(), d.isShared(), d.getExpiresOn(), expired, d.getApprovedByName(),
                d.getCreatedAt(), canManage);
    }
}
