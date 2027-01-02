package vn.antova.agents.dto;

import java.util.List;

public record TeamTemplateResponse(String code, String label, List<String> departmentCodes) {}
