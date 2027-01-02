package vn.antova.account.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AppUser;
import vn.antova.account.entity.Role;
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

    /** Xếp vai và phòng. Bid Manager giữ nguyên vai, và mỗi phòng chỉ có một trưởng phòng. */
    public void assign(AppUser user, Role role, UUID departmentId) {
        if (user.getRole() == Role.ADMIN) {
            throw conflict("admin_role_fixed", "Không đổi được vai của quản trị viên.");
        }
        if (role == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "role_not_assignable",
                    "Chỉ xếp được trưởng phòng hoặc nhân viên.");
        }
        if (role == Role.LEAD) {
            requireFreeLead(user, departmentId);
        }
        user.assign(role, departmentId);
    }

    private void requireFreeLead(AppUser user, UUID departmentId) {
        if (departmentId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "department_required", "Trưởng phòng phải thuộc một phòng.");
        }
        var taken = appUserRepo.findByCompanyIdAndDepartmentIdAndRole(user.getCompanyId(), departmentId, Role.LEAD)
                .stream().anyMatch(lead -> !lead.getId().equals(user.getId()));
        if (taken) {
            throw conflict("lead_taken", "Phòng này đã có trưởng phòng. Đổi vai người đó trước.");
        }
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public AppUser get(UUID id, UUID companyId) {
        return appUserRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy người dùng."));
    }
}
