package vn.antova.riskradar.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.riskradar.entity.FieldPackCheck;

/** Không có cột công ty: chỉ đọc theo ID của phiên bản đã lọc theo công ty. */
@Transactional(propagation = Propagation.MANDATORY)
public interface FieldPackCheckRepo extends BaseRepo<FieldPackCheck, UUID> {

    List<FieldPackCheck> findByFieldPackVersionIdInOrderBySortOrder(Collection<UUID> versionIds);
}
