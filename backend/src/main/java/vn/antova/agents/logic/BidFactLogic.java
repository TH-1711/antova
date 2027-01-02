package vn.antova.agents.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.BidFact;
import vn.antova.agents.entity.FactValue;
import vn.antova.agents.repo.BidFactRepo;

/** Số liệu đã chốt của từng gói. Mỗi lần chốt thay cả bảng và tăng phiên bản. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BidFactLogic {

    private final BidFactRepo bidFactRepo;

    public BidFactLogic(BidFactRepo bidFactRepo) {
        this.bidFactRepo = bidFactRepo;
    }

    /** Cả dòng đầu bảng. Rỗng là gói chưa chốt lần nào. */
    public List<BidFact> rows(UUID companyId, UUID bidId) {
        return bidFactRepo.findByCompanyIdAndBidId(companyId, bidId);
    }

    public boolean confirmed(UUID companyId, UUID bidId) {
        return rows(companyId, bidId).stream().anyMatch(BidFact::isHeader);
    }

    public void confirm(UUID companyId, UUID bidId, List<FactValue> values) {
        var rows = rows(companyId, bidId);
        var existing = rows.stream().filter(BidFact::isHeader).findFirst();
        existing.ifPresent(header -> header.confirm(header.getVersion() + 1));
        var header = existing.orElseGet(() -> bidFactRepo.save(BidFact.header(companyId, bidId)));
        rows.stream().filter(row -> !row.isHeader()).forEach(bidFactRepo::delete);
        values.forEach(value -> bidFactRepo.save(BidFact.item(header, value)));
    }
}
