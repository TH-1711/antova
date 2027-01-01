package vn.antova.forecast.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.FieldPackItem;

@Transactional(propagation = Propagation.MANDATORY)
public interface FieldPackItemRepo extends BaseRepo<FieldPackItem, UUID> {

    List<FieldPackItem> findByCategoryInOrderBySortOrder(Collection<String> categories);
}
