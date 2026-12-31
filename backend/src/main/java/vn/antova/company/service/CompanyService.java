package vn.antova.company.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.CompanyResponse;
import vn.antova.company.entity.Company;
import vn.antova.company.logic.CompanyLogic;

@Service
@Transactional
public class CompanyService {

    private final CompanyLogic companyLogic;

    public CompanyService(CompanyLogic companyLogic) {
        this.companyLogic = companyLogic;
    }

    public CompanyResponse create(String name) {
        return toResponse(companyLogic.create(name));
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
