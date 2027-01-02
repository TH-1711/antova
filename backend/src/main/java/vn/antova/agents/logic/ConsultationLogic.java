package vn.antova.agents.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Consultation;
import vn.antova.agents.repo.ConsultationRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ConsultationLogic {

    private final ConsultationRepo consultationRepo;

    public ConsultationLogic(ConsultationRepo consultationRepo) {
        this.consultationRepo = consultationRepo;
    }

    public Consultation save(Consultation consultation) {
        return consultationRepo.save(consultation);
    }

    /** Chỉ lịch sử của chính người hỏi, mới nhất trước. */
    public List<Consultation> mine(UUID companyId, UUID userId, UUID departmentId) {
        return consultationRepo.findTop30ByCompanyIdAndUserIdAndDepartmentIdOrderByCreatedAtDesc(
                companyId, userId, departmentId);
    }
}
