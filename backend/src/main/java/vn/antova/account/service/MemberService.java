package vn.antova.account.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.dto.MemberUpdateRequest;
import vn.antova.account.entity.AppUser;
import vn.antova.account.logic.MemberLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.DepartmentService;

/**
 * Vai và phòng luôn đọc từ database, không lấy trong token: token không hết hạn nên vai LEAD hay STAFF
 * ghi trong đó có thể đã cũ sau khi quản trị xếp lại.
 */
@Service
@Transactional
public class MemberService {

    private final MemberLogic memberLogic;

    private final DepartmentService departmentService;

    public MemberService(MemberLogic memberLogic, DepartmentService departmentService) {
        this.memberLogic = memberLogic;
        this.departmentService = departmentService;
    }

    @Transactional(readOnly = true)
    public MemberResponse current(CurrentUser current) {
        return toResponse(memberLogic.get(current.userId(), current.companyId()));
    }

    @Transactional(readOnly = true)
    public MemberResponse get(CurrentUser current, UUID id) {
        return toResponse(memberLogic.get(id, current.companyId()));
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> list(CurrentUser current) {
        return memberLogic.list(current.companyId()).stream().map(MemberService::toResponse).toList();
    }

    public MemberResponse assign(CurrentUser current, UUID id, MemberUpdateRequest request) {
        if (request.departmentId() != null) {
            departmentService.requireActive(request.departmentId(), current.companyId());
        }
        var user = memberLogic.get(id, current.companyId());
        memberLogic.assign(user, request.role(), request.departmentId());
        return toResponse(user);
    }

    private static MemberResponse toResponse(AppUser user) {
        return new MemberResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                user.getDepartmentId());
    }
}
