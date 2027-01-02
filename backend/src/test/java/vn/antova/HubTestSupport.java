package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;

/** Công ty có một gói đang soạn, trưởng phòng và nhân viên của hai phòng đầu. */
abstract class HubTestSupport extends RoleTestSupport {

    static final String HUBS = "/api/v1/hubs";
    static final String TASKS = "/api/v1/tasks";

    String admin;
    String bid;
    final List<String> departments = new ArrayList<>();
    String legal;
    String finance;

    @BeforeEach
    void company() throws Exception {
        admin = register(newEmail());
        for (var i = 0; i < 8; i++) {
            departments.add(read(fetch("/api/v1/departments", admin), "$.data[" + i + "].id").toString());
        }
        legal = memberOf(departments.get(0), "LEAD");
        finance = memberOf(departments.get(1), "LEAD");
        when(aiClient.workPackage(any())).thenReturn(packageOf(List.of()));
        bid = joined(TENDER_ID.toString());
    }

    /** Gói mới ở mức Đã lưu, chuyển sang Đang soạn mới tạo Hub được. */
    private String joined(String tender) throws Exception {
        var created = mvc.perform(post("/api/v1/tenders/" + tender + "/bids").header("Authorization", admin));
        var id = read(created, "$.data.id").toString();
        move(id, "PREPARING");
        return id;
    }

    void move(String bidId, String status) throws Exception {
        var request = json(patch("/api/v1/bids/" + bidId), "{\"status\":\"%s\"}".formatted(status));
        mvc.perform(request.header("Authorization", admin)).andExpect(status().isOk());
    }

    String memberOf(String department, String role) throws Exception {
        var token = staffOf(admin);
        var body = "{\"role\":\"%s\",\"departmentId\":\"%s\"}".formatted(role, department);
        mvc.perform(json(patch("/api/v1/members/" + idOf(token)), body).header("Authorization", admin))
                .andExpect(status().isOk());
        return token;
    }

    String idOf(String token) throws Exception {
        return read(fetch(ME, token), "$.data.id").toString();
    }

    /** Nội dung agent đủ trường. owner để trống là trưởng phòng. */
    static String config(String name, String owner) {
        return """
                {"name":"%s","icon":"bot","description":"Mô tả","actions":[],"dataScopes":["CAPABILITY"],
                 "tools":[],"steps":[],"rules":"","ownerUserId":%s,"enabled":true}
                """.formatted(name, owner == null ? "null" : "\"" + owner + "\"");
    }

    static String hubBody(String bidId, String... departmentIds) {
        var agents = List.of(departmentIds).stream()
                .map(d -> "{\"departmentId\":\"%s\"}".formatted(d))
                .collect(Collectors.joining(","));
        return "{\"bidId\":\"%s\",\"agents\":[%s]}".formatted(bidId, agents);
    }

    ResultActions createHub(String token, String body) throws Exception {
        return mvc.perform(json(HUBS, body).header("Authorization", token));
    }

    ResultActions confirmFacts(String token, String bidId, String items) throws Exception {
        var request = json(put(HUBS + "/" + bidId + "/facts"), "{\"items\":[%s]}".formatted(items));
        return mvc.perform(request.header("Authorization", token));
    }

    ResultActions saveAgent(String token, String bidId, String department, String body) throws Exception {
        var url = HUBS + "/" + bidId + "/agents/" + department;
        return mvc.perform(json(put(url), body).header("Authorization", token));
    }

    /** Một gói đã tham gia nữa của cùng công ty, trên một tin mời thầu khác. */
    String anotherBid() throws Exception {
        return joined("00000000-0000-4000-8000-000000000002");
    }

    ResultActions task(String token, String bidId, String department) throws Exception {
        var body = """
                {"bidId":"%s","departmentId":"%s","title":"Việc","detail":"Chi tiết"}
                """.formatted(bidId, department);
        return mvc.perform(json(TASKS, body).header("Authorization", token));
    }

    String taskId(String token, String bidId, String department) throws Exception {
        return read(task(token, bidId, department).andExpect(status().isCreated()), "$.data.id").toString();
    }

    ResultActions send(String token, String task, String action, String body) throws Exception {
        var request = post(TASKS + "/" + task + "/" + action);
        return mvc.perform((body.isEmpty() ? request : json(request, body)).header("Authorization", token));
    }

    void waitForTask(String task, String expected) throws Exception {
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        var seen = "";
        while (!seen.equals(expected) && System.nanoTime() < deadline) {
            Thread.sleep(50);
            seen = read(fetch(TASKS + "/" + task, admin), "$.data.status").toString();
        }
        assertThat(seen).isEqualTo(expected);
    }

    static AiClient.WorkResult packageOf(List<AiClient.WorkProposal> proposals) {
        var item = new AiClient.WorkItem("Đăng ký doanh nghiệp", false, null);
        return new AiClient.WorkResult(
                AiMode.MOCK, "Bản nháp", List.of(item), List.of(), List.of(), proposals, List.of());
    }
}
