package vn.antova.agents.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.antova.aihub.dto.DossierItemResponse;
import vn.antova.aihub.service.DossierItemService;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.agents.dto.WorkPackage;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.service.DraftService;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.service.DepartmentService;

/**
 * Đưa kết quả đã duyệt vào hồ sơ. Hồ sơ có 3 mục, nhiều phòng góp vào một mục thì ghép theo phòng.
 * Chỉ task Bid Manager giao mới vào hồ sơ, task con là đầu vào của task cha.
 */
@Service
@Transactional
public class TaskDossierService {

    private static final int MAX_CONTENT = 20_000;

    /** Phòng không có trong bảng, như phòng tự thêm, thì kết quả không vào hồ sơ. */
    private static final Map<String, String> SECTIONS = Map.of(
            "LEGAL", "COVER_LETTER",
            "SALES", "CAPABILITY", "FINANCE", "CAPABILITY", "HR", "CAPABILITY",
            "TECHNICAL", "TECHNICAL", "PROJECT", "TECHNICAL", "PURCHASING", "TECHNICAL", "WAREHOUSE", "TECHNICAL");

    private final TaskLogic taskLogic;
    private final DepartmentService departmentService;
    private final DraftService draftService;
    private final JsonMapper json;
    private final HubLogic hubLogic;
    private final DossierItemService itemService;

    public TaskDossierService(
            TaskLogic taskLogic, DepartmentService departmentService, DraftService draftService, JsonMapper json,
            HubLogic hubLogic, DossierItemService itemService) {
        this.taskLogic = taskLogic;
        this.departmentService = departmentService;
        this.draftService = draftService;
        this.json = json;
        this.hubLogic = hubLogic;
        this.itemService = itemService;
    }

    /** Gọi sau khi task chuyển sang Đã đóng. */
    void collect(CurrentUser user, Task approved) {
        var brief = approved.getBrief();
        var items = itemService.list(user, brief.bidId());
        if (!items.isEmpty()) {
            if (brief.parentId() == null && brief.assignerDepartmentId() == null) {
                requireChoice(approved);
                fill(user, brief.bidId(), approved.getDossierItemId(), items, approved);
            }
            return;
        }
        var departments = departmentService.list(user).stream()
                .collect(Collectors.toMap(DepartmentResponse::id, d -> d));
        var hub = !hubLogic.team(user.companyId(), brief.bidId()).isEmpty();
        var section = sectionOf(departments.get(brief.departmentId()).code(), hub);
        if (section == null || brief.parentId() != null || brief.assignerDepartmentId() != null) {
            return;
        }
        var parts = taskLogic.list(user.companyId()).stream()
                .filter(t -> belongs(t, approved, section, departments, hub))
                .sorted(Comparator.comparing(Task::getCreatedAt))
                .toList();
        var citations = parts.stream().flatMap(t -> citations(t).stream()).distinct().toList();
        if (citations.isEmpty()) {
            taskLogic.addMessage(approved, "Hệ thống", MessageKind.SYSTEM,
                    "Kết quả không có căn cứ trong HSMT nên chưa đưa vào hồ sơ.");
            return;
        }
        var mode = AiMode.valueOf(parts.stream().map(Task::getAiMode).filter(m -> m != null).findFirst().orElseThrow());
        draftService.accept(user, brief.bidId(), section, null, mode, content(parts, departments), citations);
    }

    /** Task đã duyệt chuyển mục: dựng lại cả mục cũ lẫn mục mới. */
    void move(CurrentUser user, Task task, UUID previous) {
        var bidId = task.getBrief().bidId();
        var items = itemService.list(user, bidId);
        if (previous != null && !previous.equals(task.getDossierItemId())) {
            draftService.clearItem(user, bidId, previous);
            fill(user, bidId, previous, items, task);
        }
        fill(user, bidId, task.getDossierItemId(), items, task);
    }

    private static void requireChoice(Task task) {
        if (task.getDossierItemId() == null && !task.isNoDossier()) {
            throw new ApiException(HttpStatus.CONFLICT, "item_required",
                    "Chọn mục hồ sơ cho task, hoặc chọn Không đưa vào hồ sơ, rồi mới duyệt.");
        }
    }

    /** Các task đã duyệt cùng một mục ghép thành một bản. */
    private void fill(CurrentUser user, UUID bidId, UUID itemId, List<DossierItemResponse> items, Task trigger) {
        var item = items.stream().filter(i -> i.id().equals(itemId) && i.draftKind() != null).findFirst();
        if (item.isEmpty()) {
            return;
        }
        var parts = taskLogic.list(user.companyId()).stream()
                .filter(t -> t.getStatus() == TaskStatus.DONE && itemId.equals(t.getDossierItemId()))
                .sorted(Comparator.comparing(Task::getCreatedAt))
                .toList();
        if (parts.isEmpty()) {
            return;
        }
        var citations = parts.stream().flatMap(t -> citations(t).stream()).distinct().toList();
        if (citations.isEmpty()) {
            taskLogic.addMessage(trigger, "Hệ thống", MessageKind.SYSTEM,
                    "Kết quả không có căn cứ trong HSMT nên chưa đưa vào hồ sơ.");
            return;
        }
        var departments = departmentService.list(user).stream()
                .collect(Collectors.toMap(DepartmentResponse::id, d -> d));
        var mode = AiMode.valueOf(parts.stream().map(Task::getAiMode).filter(m -> m != null).findFirst().orElseThrow());
        draftService.accept(user, bidId, item.get().draftKind(), itemId, mode, content(parts, departments), citations);
    }

    private static boolean belongs(
            Task task, Task approved, String section, Map<java.util.UUID, DepartmentResponse> departments,
            boolean hub) {
        var brief = task.getBrief();
        return task.getStatus() == TaskStatus.DONE
                && brief.bidId().equals(approved.getBrief().bidId())
                && brief.parentId() == null && brief.assignerDepartmentId() == null
                && section.equals(sectionOf(departments.get(brief.departmentId()).code(), hub));
    }

    /** Gói có Hub thì Bid Manager tự soạn đơn dự thầu, nên bài của Pháp chế vào mục Năng lực. */
    private static String sectionOf(String departmentCode, boolean hub) {
        return hub && "LEGAL".equals(departmentCode) ? "CAPABILITY" : SECTIONS.get(departmentCode);
    }

    private static String content(List<Task> parts, Map<java.util.UUID, DepartmentResponse> departments) {
        var text = parts.size() == 1 ? parts.getFirst().getResult() : parts.stream()
                .map(t -> departments.get(t.getBrief().departmentId()).name() + "\n" + t.getResult())
                .collect(Collectors.joining("\n\n"));
        if (text.length() > MAX_CONTENT) {
            throw new ApiException(HttpStatus.CONFLICT, "section_too_long",
                    "Nội dung gộp của mục này quá 20000 ký tự. Yêu cầu phòng rút gọn.");
        }
        return text;
    }

    private List<CitationData> citations(Task task) {
        if (task.getPackageJson() == null) {
            return List.of();
        }
        return json.readValue(task.getPackageJson(), WorkPackage.class).citations().stream()
                .map(c -> new CitationData(c.page(), c.quote()))
                .toList();
    }
}
