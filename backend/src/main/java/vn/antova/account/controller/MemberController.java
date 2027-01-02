package vn.antova.account.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.dto.MemberUpdateRequest;
import vn.antova.account.service.MemberService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public DataResponse<List<MemberResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(memberService.list(CurrentUser.from(jwt)));
    }

    @PatchMapping("/{id}")
    public DataResponse<MemberResponse> assign(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody MemberUpdateRequest request) {
        return new DataResponse<>(memberService.assign(CurrentUser.from(jwt), id, request));
    }
}
