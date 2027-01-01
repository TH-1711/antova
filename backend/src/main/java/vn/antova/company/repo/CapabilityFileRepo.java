package vn.antova.company.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.dto.CapabilityFileResponse;
import vn.antova.company.entity.CapabilityFile;

@Transactional(propagation = Propagation.MANDATORY)
public interface CapabilityFileRepo extends BaseRepo<CapabilityFile, UUID> {

    Optional<CapabilityFile> findByIdAndCompanyId(UUID id, UUID companyId);

    boolean existsByIdAndCompanyId(UUID id, UUID companyId);

    long countByCompanyId(UUID companyId);

    long countByCompanyIdAndIdIn(UUID companyId, Collection<UUID> ids);

    /** Không lấy cột content. Số dòng đã bị chặn bởi CapabilityFileLogic.MAX_FILES. */
    @Query("""
            select new vn.antova.company.dto.CapabilityFileResponse(
                f.id, f.fileName, f.contentType, f.sizeBytes, f.uploadedAt)
            from CapabilityFile f
            where f.companyId = :companyId
            order by f.uploadedAt desc, f.id
            """)
    List<CapabilityFileResponse> listInfo(UUID companyId);

    /** Xóa thẳng, không nạp nội dung file lên trước. */
    @Modifying
    @Query("delete from CapabilityFile f where f.id = :id and f.companyId = :companyId")
    void deleteOwned(UUID id, UUID companyId);
}
