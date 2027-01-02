package vn.antova.forecast.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.dto.BidFileHash;
import vn.antova.forecast.dto.BidFileResponse;
import vn.antova.forecast.entity.BidFile;

@Transactional(propagation = Propagation.MANDATORY)
public interface BidFileRepo extends BaseRepo<BidFile, UUID> {

    Optional<BidFile> findByIdAndCompanyIdAndBidIdAndPurpose(UUID id, UUID companyId, UUID bidId, String purpose);

    Optional<BidFile> findByCompanyIdAndBidIdAndPurposeAndFileName(
            UUID companyId, UUID bidId, String purpose, String fileName);

    long countByCompanyIdAndBidIdAndPurpose(UUID companyId, UUID bidId, String purpose);

    /** Không lấy cột content. Số dòng đã bị chặn bởi BidFileLogic.MAX_FILES. */
    @Query("""
            select new vn.antova.forecast.dto.BidFileResponse(
                f.id, f.fileName, f.contentType, f.sizeBytes, f.uploadedAt, f.dossierItemId, f.price)
            from BidFile f
            where f.companyId = :companyId and f.bidId = :bidId and f.purpose = 'DOSSIER'
            order by f.fileName, f.id
            """)
    List<BidFileResponse> listInfo(UUID companyId, UUID bidId);

    /** Không lấy cột content. */
    @Query("""
            select new vn.antova.forecast.dto.BidFileHash(f.id, f.fileName, f.sha256)
            from BidFile f
            where f.companyId = :companyId and f.bidId = :bidId and f.purpose = 'DOSSIER'
            order by f.fileName, f.id
            """)
    List<BidFileHash> listHashes(UUID companyId, UUID bidId);

    /** Xóa thẳng, không nạp nội dung file lên trước. Trả số dòng đã xóa. */
    @Modifying
    @Query("delete from BidFile f where f.id = :id and f.companyId = :companyId and f.bidId = :bidId and f.purpose = 'DOSSIER'")
    int deleteOwned(UUID id, UUID companyId, UUID bidId);
}
