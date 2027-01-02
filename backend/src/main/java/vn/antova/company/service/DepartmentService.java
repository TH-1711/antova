package vn.antova.company.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.DepartmentRequest;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.dto.DepartmentUpdateRequest;
import vn.antova.company.entity.Department;
import vn.antova.company.logic.DepartmentLogic;

@Service
@Transactional
public class DepartmentService {

    private final DepartmentLogic departmentLogic;

    public DepartmentService(DepartmentLogic departmentLogic) {
        this.departmentLogic = departmentLogic;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> list(CurrentUser current) {
        return departmentLogic.list(current.companyId()).stream().map(DepartmentService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse get(CurrentUser current, UUID id) {
        return toResponse(departmentLogic.get(id, current.companyId()));
    }

    public DepartmentResponse create(CurrentUser current, DepartmentRequest request) {
        return toResponse(departmentLogic.create(current.companyId(), request.name().strip()));
    }

    public DepartmentResponse update(CurrentUser current, UUID id, DepartmentUpdateRequest request) {
        var department = departmentLogic.get(id, current.companyId());
        department.update(request.name().strip(), request.active());
        return toResponse(department);
    }

    /** Cho module khác kiểm phòng được gán là của công ty mình và đang bật. */
    @Transactional(readOnly = true)
    public void requireActive(UUID id, UUID companyId) {
        if (!departmentLogic.get(id, companyId).isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "department_inactive", "Phòng này đang tắt.");
        }
    }

    private static DepartmentResponse toResponse(Department department) {
        return new DepartmentResponse(
                department.getId(), department.getCode(), department.getName(), department.isActive());
    }
}
