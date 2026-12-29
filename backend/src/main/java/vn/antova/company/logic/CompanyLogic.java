package vn.antova.company.logic;

import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.company.entity.Company;
import vn.antova.company.repo.CompanyRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class CompanyLogic {

    private final CompanyRepo companyRepo;

    public CompanyLogic(CompanyRepo companyRepo) {
        this.companyRepo = companyRepo;
    }

    public Company create(String name) {
        return companyRepo.save(new Company(name.strip()));
    }

    public Company get(UUID id) {
        return companyRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy công ty."));
    }
}
