package vn.antova.account.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AppUser;
import vn.antova.account.repo.AppUserRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class MemberLogic {

    private final AppUserRepo appUserRepo;

    public MemberLogic(AppUserRepo appUserRepo) {
        this.appUserRepo = appUserRepo;
    }

    public List<AppUser> list(UUID companyId) {
        return appUserRepo.findByCompanyIdOrderByFullName(companyId);
    }

    public AppUser get(UUID id, UUID companyId) {
        return appUserRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy người dùng."));
    }
}
