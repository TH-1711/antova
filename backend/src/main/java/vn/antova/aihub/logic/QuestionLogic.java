package vn.antova.aihub.logic;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.CasesUsed;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.entity.Citation;
import vn.antova.aihub.entity.Question;
import vn.antova.aihub.repo.CitationRepo;
import vn.antova.aihub.repo.QuestionRepo;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRunLogic;
import vn.antova.common.persistence.Explanations;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class QuestionLogic extends BidRunLogic<Question> {

    private final CitationRepo citationRepo;

    public QuestionLogic(QuestionRepo questionRepo, CitationRepo citationRepo) {
        super(questionRepo);
        this.citationRepo = citationRepo;
    }

    public Question start(UUID companyId, UUID bidId, String text) {
        return insert(new Question(companyId, bidId, text.strip(), Instant.now()));
    }

    /**
     * Có câu trả lời thì phải có căn cứ: câu trích, hoặc ca trượt đã gửi kèm câu hỏi. Không tìm thấy thì câu trả lời
     * nói rõ điều đó và không có câu trích.
     */
    public void complete(
            UUID id, AiMode mode, boolean found, String answer, List<CitationData> citations, CasesUsed cases,
            String explanation) {
        var question = findPending(id).orElse(null);
        if (question == null) {
            return;
        }
        var groundsFit = found ? !citations.isEmpty() || cases.isGrounded() : citations.isEmpty();
        if (!groundsFit || !citations.stream().allMatch(CitationData::hasSource)) {
            question.fail("AI trả lời thiếu căn cứ.");
            return;
        }
        citationRepo.saveAll(citations.stream().map(c -> Citation.ofQuestion(id, c.page(), c.quote())).toList());
        question.complete(mode, answer, Explanations.fit(explanation, id));
    }

    /** Lấy một lần cho nhiều câu hỏi, gom theo ID của câu hỏi. */
    public Map<UUID, List<Citation>> citationsOf(Collection<UUID> questionIds) {
        return citationRepo.findByQuestionIdInOrderByPageNumberAscIdAsc(questionIds).stream()
                .collect(Collectors.groupingBy(Citation::getQuestionId));
    }
}
