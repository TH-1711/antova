package vn.antova.riskradar.logic;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.riskradar.dto.FieldPackResponse;
import vn.antova.riskradar.dto.LossCaseResponse;
import vn.antova.riskradar.dto.PackCheck;
import vn.antova.riskradar.entity.CheckTemplate;
import vn.antova.riskradar.entity.FieldPackCheck;
import vn.antova.riskradar.entity.FieldPackVersion;
import vn.antova.riskradar.repo.FieldPackCheckRepo;
import vn.antova.riskradar.repo.FieldPackVersionRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class FieldPackLogic {

    private final FieldPackVersionRepo versionRepo;
    private final FieldPackCheckRepo checkRepo;

    public FieldPackLogic(FieldPackVersionRepo versionRepo, FieldPackCheckRepo checkRepo) {
        this.versionRepo = versionRepo;
        this.checkRepo = checkRepo;
    }

    /**
     * Giữ số phiên bản kế tiếp. Gọi trước khi đọc mẫu đã duyệt: hai lượt duyệt cùng lúc thì một lượt vấp
     * ràng buộc unique, nên không bản nào phát hành thiếu mẫu của lượt kia.
     */
    public FieldPackVersion open(UUID companyId, String category) {
        var next = latest(companyId, category).map(v -> v.getVersion() + 1).orElse(1);
        return versionRepo.saveAndFlush(new FieldPackVersion(companyId, category, next, Instant.now()));
    }

    /** Chụp các mẫu vào phiên bản vừa mở, giữ nguyên thứ tự. */
    public void fill(FieldPackVersion pack, List<CheckTemplate> approved) {
        checkRepo.saveAll(IntStream.range(0, approved.size())
                .mapToObj(order -> new FieldPackCheck(pack.getId(), order, approved.get(order)))
                .toList());
    }

    public Optional<FieldPackVersion> latest(UUID companyId, String category) {
        return versionRepo.findFirstByCompanyIdAndCategoryOrderByVersionDesc(companyId, category);
    }

    public Optional<FieldPackVersion> numbered(UUID companyId, String category, int version) {
        return versionRepo.findByCompanyIdAndCategoryAndVersion(companyId, category, version);
    }

    public List<FieldPackVersion> latestOf(UUID companyId, Collection<String> categories) {
        return versionRepo.findLatest(companyId, categories);
    }

    /** Lấy một lần cho nhiều phiên bản, theo thứ tự trong gói. */
    public List<FieldPackCheck> checksOf(Collection<UUID> versionIds) {
        return checkRepo.findByFieldPackVersionIdInOrderBySortOrder(versionIds);
    }

    /** Nối điểm kiểm vào bài học của ca gốc. Ca không có điểm kiểm trong bản mới nhất thì giữ nguyên. */
    public List<LossCaseResponse> annotate(List<LossCaseResponse> cases, List<FieldPackResponse> latest) {
        var packs = latest.stream().collect(Collectors.toMap(FieldPackResponse::category, Function.identity()));
        return cases.stream().map(c -> annotate(c, packs.get(c.category()))).toList();
    }

    private static LossCaseResponse annotate(LossCaseResponse c, FieldPackResponse pack) {
        if (pack == null) {
            return c;
        }
        var titles = pack.checks().stream()
                .filter(check -> c.id().equals(check.lossCaseId()))
                .map(PackCheck::title)
                .collect(Collectors.joining("; "));
        if (titles.isEmpty()) {
            return c;
        }
        var note = "\nĐiểm kiểm đã duyệt (gói %s bản %d): %s".formatted(pack.category(), pack.version(), titles);
        return new LossCaseResponse(c.id(), c.title(), c.category(), c.reason(), c.lesson() + note, c.shared());
    }
}
