package vn.antova.company.logic;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.company.entity.Department;
import vn.antova.company.repo.DepartmentRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DepartmentLogic {

    /** Phải khớp danh sách trong 025-department.sql, là phần cấp cho công ty đã có. */
    private static final List<String[]> DEFAULTS = List.of(
            new String[] {"LEGAL", "Pháp chế"}, new String[] {"FINANCE", "Tài chính"},
            new String[] {"SALES", "Kinh doanh"}, new String[] {"PURCHASING", "Mua hàng"},
            new String[] {"HR", "Nhân sự"}, new String[] {"WAREHOUSE", "Kho thiết bị"},
            new String[] {"TECHNICAL", "Kỹ thuật"}, new String[] {"PROJECT", "Quản lý dự án"});

    private final DepartmentRepo departmentRepo;

    public DepartmentLogic(DepartmentRepo departmentRepo) {
        this.departmentRepo = departmentRepo;
    }

    public void createDefaults(UUID companyId) {
        departmentRepo.saveAll(IntStream.range(0, DEFAULTS.size())
                .mapToObj(i -> new Department(companyId, DEFAULTS.get(i)[0], DEFAULTS.get(i)[1], i + 1))
                .toList());
    }

    public Department create(UUID companyId, String name) {
        var code = "CUSTOM_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        var position = list(companyId).size() + 1;
        return departmentRepo.save(new Department(companyId, code, name, position));
    }

    public List<Department> list(UUID companyId) {
        return departmentRepo.findByCompanyIdOrderByPositionNo(companyId);
    }

    public Department get(UUID id, UUID companyId) {
        return departmentRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy phòng ban."));
    }
}
