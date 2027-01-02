package vn.antova.agents.dto;

import java.util.List;
import vn.antova.aihub.dto.RequirementResponse;

/** Yêu cầu HSMT thuộc một phòng không có trong đội, chưa ai nhận. */
public record UnclaimedResponse(
        String departmentCode, String departmentName, List<RequirementResponse> requirements) {}
