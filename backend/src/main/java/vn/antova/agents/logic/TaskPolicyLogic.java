package vn.antova.agents.logic;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskActor;
import vn.antova.common.web.ApiException;

/** Ai được xem, làm và duyệt một task. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskPolicyLogic {

    /** Bid Manager thấy hết. Người khác thấy task phòng mình nhận, người đại diện thấy cả task phòng mình giao. */
    public boolean canView(Task task, TaskActor actor) {
        var brief = task.getBrief();
        return actor.admin()
                || brief.departmentId().equals(actor.departmentId())
                || canApprove(task, actor);
    }

    /** Người đại diện bên giao duyệt gửi và duyệt kết quả. */
    public boolean canApprove(Task task, TaskActor actor) {
        var assigner = task.getBrief().assignerDepartmentId();
        return actor.admin() || assigner != null && actor.represents(assigner);
    }

    public boolean canWork(Task task, TaskActor actor) {
        return actor.admin() || task.getBrief().departmentId().equals(actor.departmentId());
    }

    public void require(boolean allowed) {
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Bạn không có quyền làm việc này với task.");
        }
    }
}
