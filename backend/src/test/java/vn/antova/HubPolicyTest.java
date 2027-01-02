package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.antova.common.ai.AiClient;

/** Ai được sửa đội, và đội của gói chi phối việc giao, chạy, duyệt task thế nào. */
class HubPolicyTest extends HubTestSupport {

    String staff;
    String otherStaff;

    @BeforeEach
    void staff() throws Exception {
        staff = memberOf(departments.get(0), "STAFF");
        otherStaff = memberOf(departments.get(0), "STAFF");
    }

    @Test
    void nguoiDaiDienSuaDuocCauHinhCuaMinhMaThoi() throws Exception {
        var other = anotherBid();
        var mine = idOf(staff);
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        createHub(admin, hubBody(other, departments.get(0))).andExpect(status().isCreated());
        saveAgent(admin, bid, departments.get(0), config("Agent", mine)).andExpect(status().isOk());

        saveAgent(staff, bid, departments.get(0), config("Đã sửa", mine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.members[0].agent.name").value("Đã sửa"));
        saveAgent(staff, bid, departments.get(0), config("Agent", idOf(otherStaff)))
                .andExpect(status().isForbidden());
        saveAgent(staff, bid, departments.get(0), config("Agent", null)).andExpect(status().isForbidden());
        saveAgent(staff, bid, departments.get(1), config("Agent", null)).andExpect(status().isForbidden());
        saveAgent(staff, other, departments.get(0), config("Agent", null)).andExpect(status().isForbidden());
        saveAgent(legal, bid, departments.get(0), config("Agent", mine)).andExpect(status().isForbidden());
        saveAgent(legal, other, departments.get(0), config("Trưởng phòng", null)).andExpect(status().isOk());
        remove(HUBS + "/" + bid + "/agents/" + departments.get(0), staff).andExpect(status().isForbidden());
    }

    @Test
    void choPhongRaKhoiDoiThiKhongGiaoDuocVaThemLaiDuoc() throws Exception {
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        confirmFacts(admin, bid, "").andExpect(status().isOk());
        var task = taskId(admin, bid, departments.get(1));

        remove(HUBS + "/" + bid + "/agents/" + departments.get(1), admin).andExpect(status().isNoContent());

        task(admin, bid, departments.get(1)).andExpect(jsonPath("$.error.code").value("not_in_team"));
        send(admin, task, "dispatches", "").andExpect(jsonPath("$.error.code").value("not_in_team"));
        remove(HUBS + "/" + bid + "/agents/" + departments.get(0), admin)
                .andExpect(jsonPath("$.error.code").value("last_member"));
        saveAgent(admin, bid, departments.get(1), config("Agent", null)).andExpect(status().isOk());
        send(admin, task, "dispatches", "").andExpect(status().isOk());
    }

    @Test
    void goiChuaCoHubThiSuaDoiBaoChuaTao() throws Exception {
        saveAgent(admin, bid, departments.get(0), config("Agent", null))
                .andExpect(jsonPath("$.error.code").value("no_hub"));
    }

    @Test
    void moiGoiMotNguoiDaiDien() throws Exception {
        var other = anotherBid();
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        createHub(admin, hubBody(other, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        saveAgent(admin, bid, departments.get(0), config("Agent", idOf(staff))).andExpect(status().isOk());
        saveAgent(admin, other, departments.get(0), config("Agent", idOf(otherStaff))).andExpect(status().isOk());

        confirmFacts(admin, bid, "").andExpect(status().isOk());
        var first = taskId(legal, bid, departments.get(1));
        var second = taskId(legal, other, departments.get(1));

        fetch(TASKS + "/" + first, staff).andExpect(jsonPath("$.data.canApprove").value(true));
        fetch(TASKS + "/" + second, staff).andExpect(status().isNotFound());
        fetch(TASKS + "/" + second, otherStaff).andExpect(jsonPath("$.data.canApprove").value(true));
        fetch(TASKS + "/" + first, otherStaff).andExpect(status().isNotFound());
        fetch(TASKS + "/" + first, legal).andExpect(status().isNotFound());
        send(staff, second, "dispatches", "").andExpect(status().isNotFound());
        send(staff, first, "dispatches", "").andExpect(status().isOk());
    }

    @Test
    void goiCoHubThiAiChayBangCauHinhCuaGoiVaChiBietPhongTrongDoi() throws Exception {
        var financeCode = read(fetch("/api/v1/departments", admin), "$.data[1].code").toString();
        var salesCode = read(fetch("/api/v1/departments", admin), "$.data[2].code").toString();
        var proposals = List.of(
                new AiClient.WorkProposal(financeCode, "Bảo lãnh", "Xin bảo lãnh."),
                new AiClient.WorkProposal(salesCode, "Hợp đồng", "Tìm hợp đồng."));
        when(aiClient.workPackage(any())).thenReturn(packageOf(proposals));
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        saveAgent(admin, bid, departments.get(0), config("Agent riêng của gói", null)).andExpect(status().isOk());
        confirmFacts(admin, bid, "").andExpect(status().isOk());
        var task = taskId(admin, bid, departments.get(0));

        send(admin, task, "dispatches", "").andExpect(status().isOk());
        waitForTask(task, "REVIEW");

        var input = ArgumentCaptor.forClass(Object.class);
        verify(aiClient, timeout(5000)).workPackage(input.capture());
        assertThat(input.getValue().toString())
                .contains("Agent riêng của gói", "code=" + financeCode).doesNotContain("code=" + salesCode);
        fetch(TASKS, admin).andExpect(jsonPath("$.data.length()").value(2));
    }
}
