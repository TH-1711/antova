package vn.antova.company.logic;

import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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

    /** Mã sai kiểu gì cũng báo một lời, để không dò được mã gần đúng. */
    public Company findByInviteCode(String inviteCode) {
        // Người dùng hay dán kèm dấu cách, gạch nối hoặc gõ chữ thường.
        var code = inviteCode.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return companyRepo.findByInviteCode(code)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "invalid_invite_code",
                        "Mã mời không đúng. Kiểm tra lại với quản trị viên của công ty."));
    }

    /** Khóa dòng công ty tới khi transaction kết thúc. */
    public void lock(UUID id) {
        companyRepo.lockById(id);
    }

    public Company get(UUID id) {
        return companyRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy công ty."));
    }
}
