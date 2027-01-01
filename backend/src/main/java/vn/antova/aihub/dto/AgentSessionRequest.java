package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** agents để trống thì cả bốn agent cùng soạn. */
public record AgentSessionRequest(
        @NotBlank(message = "Chọn loại phiên.") String kind,
        @Size(max = 4, message = "Tối đa bốn agent.") List<@NotBlank String> agents) {}
