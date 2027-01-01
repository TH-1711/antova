package vn.antova.account.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.entity.AppUser;
import vn.antova.account.logic.MemberLogic;
import vn.antova.common.security.CurrentUser;

/**
 * Vai và phòng luôn đọc từ database, không lấy trong token: token không hết hạn nên vai LEAD hay STAFF
 * ghi trong đó có thể đã cũ sau khi quản trị xếp lại.
 */
@Service
@Transactional
public class MemberService {

    private final MemberLogic memberLogic;

    public MemberService(MemberLogic memberLogic) {
        this.memberLogic = memberLogic;
    }

    @Transactional(readOnly = true)
    public MemberResponse current(CurrentUser current) {
        return toResponse(memberLogic.get(current.userId(), current.companyId()));
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> list(CurrentUser current) {
        return memberLogic.list(current.companyId()).stream().map(MemberService::toResponse).toList();
    }

    private static MemberResponse toResponse(AppUser user) {
        return new MemberResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                user.getDepartmentId());
    }
}
