package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.service.MemberService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.logic.BidLogic;
import vn.antova.forecast.logic.PriceAccessLogic;

/** Quyền xem giá theo từng gói. Bid Manager luôn xem được. Đọc lại mỗi lần, nên gỡ quyền có hiệu lực ngay. */
@Service
@Transactional
public class PriceAccessService {

    private final PriceAccessLogic accessLogic;
    private final BidLogic bidLogic;
    private final MemberService memberService;

    public PriceAccessService(PriceAccessLogic accessLogic, BidLogic bidLogic, MemberService memberService) {
        this.accessLogic = accessLogic;
        this.bidLogic = bidLogic;
        this.memberService = memberService;
    }

    @Transactional(readOnly = true)
    public boolean canView(CurrentUser user, UUID bidId) {
        return isAdmin(user) || accessLogic.viewers(user.companyId(), bidId).contains(user.userId());
    }

    @Transactional(readOnly = true)
    public List<UUID> viewers(CurrentUser user, UUID bidId) {
        requireAdmin(user);
        bidLogic.get(user.companyId(), bidId);
        return accessLogic.viewers(user.companyId(), bidId);
    }

    public List<UUID> choose(CurrentUser user, UUID bidId, List<UUID> userIds) {
        requireAdmin(user);
        bidLogic.lock(user.companyId(), bidId);
        var members = memberService.list(user).stream().map(MemberResponse::id).toList();
        if (!members.containsAll(userIds)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_member", "Người này không thuộc công ty.");
        }
        accessLogic.replace(user.companyId(), bidId, userIds);
        return accessLogic.viewers(user.companyId(), bidId);
    }

    private boolean isAdmin(CurrentUser user) {
        return memberService.list(user).stream().anyMatch(m -> m.id().equals(user.userId()) && m.admin());
    }

    private void requireAdmin(CurrentUser user) {
        if (!isAdmin(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Chỉ Bid Manager chọn được người xem giá.");
        }
    }
}
