package vn.antova.forecast.repo;

import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.TenderRejection;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderRejectionRepo extends BaseRepo<TenderRejection, UUID> {

    /** Xóa một lệnh, chạy ngay: xóa qua entity sẽ bị flush sau lệnh thêm và đụng ràng buộc unique. */
    @Modifying
    @Query("delete from TenderRejection r where r.companyId = :companyId")
    void deleteByCompanyId(UUID companyId);
}
