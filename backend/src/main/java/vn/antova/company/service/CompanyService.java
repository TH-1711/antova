package vn.antova.company.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.CompanyResponse;
import vn.antova.company.entity.Company;
import vn.antova.company.logic.CompanyLogic;
import vn.antova.company.logic.DepartmentLogic;

@Service
@Transactional
public class CompanyService {

    private final CompanyLogic companyLogic;

    private final DepartmentLogic departmentLogic;

    public CompanyService(CompanyLogic companyLogic, DepartmentLogic departmentLogic) {
        this.companyLogic = companyLogic;
        this.departmentLogic = departmentLogic;
    }

    public CompanyResponse create(String name) {
        var company = companyLogic.create(name);
        departmentLogic.createDefaults(company.getId());
        return toResponse(company);
    }

    /**
     * Cho các transaction của một công ty chạy lần lượt: bên gọi khóa trước khi đọc thứ mình sắp ghi tiếp,
     * lượt sau đọc được thứ lượt trước vừa commit.
     */
    public void lock(UUID id) {
        companyLogic.lock(id);
    }

    @Transactional(readOnly = true)
    public CompanyResponse findByInviteCode(String inviteCode) {
        return toResponse(companyLogic.findByInviteCode(inviteCode));
    }

    /** Ai được xem mã là việc của bên gọi, nên mã không nằm trong CompanyResponse. */
    @Transactional(readOnly = true)
    public String inviteCode(UUID id) {
        return companyLogic.get(id).getInviteCode();
    }

    @Transactional(readOnly = true)
    public CompanyResponse get(UUID id) {
        return toResponse(companyLogic.get(id));
    }

    private static CompanyResponse toResponse(Company company) {
        return new CompanyResponse(company.getId(), company.getName());
    }
}
