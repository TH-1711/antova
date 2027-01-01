package vn.antova.company.repo;

import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.TasteProfile;

@Transactional(propagation = Propagation.MANDATORY)
public interface TasteProfileRepo extends BaseRepo<TasteProfile, UUID> {}
