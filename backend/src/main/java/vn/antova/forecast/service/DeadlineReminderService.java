package vn.antova.forecast.service;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.DeadlineReminderResponse;
import vn.antova.forecast.dto.ReminderRunResponse;
import vn.antova.forecast.logic.DeadlineReminderLogic;

@Service
@Transactional
public class DeadlineReminderService {

    private final DeadlineReminderLogic logic;

    public DeadlineReminderService(DeadlineReminderLogic logic) {
        this.logic = logic;
    }

    public ReminderRunResponse run() {
        return new ReminderRunResponse(logic.remind(Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<DeadlineReminderResponse> list(CurrentUser user) {
        return logic.current(user.companyId(), Instant.now());
    }
}
