package vn.antova.agents.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Task;
import vn.antova.aihub.service.DossierItemService;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.DepartmentService;

/** Giao task thì điền sẵn mục hồ sơ của phòng nhận. Task con và task phòng này giao phòng kia thì để trống. */
@Service
@Transactional
public class TaskItemPrefillService {

    private final DossierItemService itemService;
    private final DepartmentService departmentService;

    public TaskItemPrefillService(DossierItemService itemService, DepartmentService departmentService) {
        this.itemService = itemService;
        this.departmentService = departmentService;
    }

    void prefill(CurrentUser current, Task task) {
        var brief = task.getBrief();
        if (brief.parentId() != null || brief.assignerDepartmentId() != null) {
            return;
        }
        var code = departmentService.get(current, brief.departmentId()).code();
        itemService.list(current, brief.bidId()).stream()
                .filter(i -> i.removedReason() == null && code.equals(i.departmentCode()))
                .filter(i -> i.draftKind() != null)
                .findFirst()
                .ifPresent(i -> task.file(i.id(), false));
    }
}
