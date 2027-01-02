package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.agents.dto.WorkPackageInput;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;
import vn.antova.riskradar.dto.RelevantCase;

/** Đề xuất, duyệt gửi, làm, duyệt kết quả và giới hạn giao tiếp giữa các phòng. */
@ExtendWith(OutputCaptureExtension.class)
class TaskApiTest extends RoleTestSupport {

    private static final String TASKS = "/api/v1/tasks";

    @Autowired
    JdbcTemplate jdbc;

    String admin;
    String legal;
    String finance;
    String bid;
    String[] departments = new String[3];

    @BeforeEach
    void company() throws Exception {
        admin = register(newEmail());
        for (var i = 0; i < departments.length; i++) {
            departments[i] = read(fetch("/api/v1/departments", admin), "$.data[" + i + "].id").toString();
        }
        legal = leadOf(departments[0]);
        finance = leadOf(departments[1]);
        when(aiClient.workPackage(any())).thenReturn(packageOf(List.of(), List.of()));
        var created = mvc.perform(post(TENDER + "/bids").header("Authorization", admin));
        bid = read(created, "$.data.id").toString();
    }

    @Test
    void chiNguoiGiaoDuyetGuiVaDuyetKetQua() throws Exception {
        var task = propose(admin, departments[0], null);

        send(legal, task, "dispatches", "").andExpect(status().isForbidden());
        send(finance, task, "dispatches", "").andExpect(status().isNotFound());
        send(admin, task, "dispatches", "").andExpect(jsonPath("$.data.status").value("QUEUED"));
        waitFor(admin, task, "REVIEW");
        send(admin, task, "dispatches", "").andExpect(status().isConflict());
        send(legal, task, "results", "{\"content\":\"Đã đủ giấy tờ\"}")
                .andExpect(jsonPath("$.data.status").value("REVIEW"));
        send(legal, task, "reviews", "{\"decision\":\"APPROVE\"}").andExpect(status().isForbidden());
        send(admin, task, "reviews", "{\"decision\":\"RETURN\"}").andExpect(status().isBadRequest());
        send(admin, task, "reviews", "{\"decision\":\"RETURN\",\"comment\":\"Thiếu phụ lục\"}")
                .andExpect(jsonPath("$.data.status").value("QUEUED"));
        waitFor(admin, task, "REVIEW");
        send(legal, task, "results", "{\"content\":\"Đã bổ sung\"}").andExpect(status().isOk());
        send(admin, task, "reviews", "{\"decision\":\"APPROVE\"}").andExpect(jsonPath("$.data.status").value("DONE"));
    }

    @Test
    void guiTaskThiGoiGuiMailMotLan(CapturedOutput output) throws Exception {
        var task = propose(admin, departments[0], null);
        assertThat(output).doesNotContain("[MAIL GIẢ LẬP] Task mới gửi người đại diện phòng: Việc");

        send(admin, task, "dispatches", "").andExpect(status().isOk());

        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        while (!output.getOut().contains("[MAIL GIẢ LẬP]") && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(output.getOut()).containsOnlyOnce("[MAIL GIẢ LẬP]");
    }

    @Test
    void truongPhongGiaoSangPhongKhacThiTuDuyet() throws Exception {
        var task = propose(finance, departments[0], null);

        send(finance, task, "dispatches", "").andExpect(jsonPath("$.data.canApprove").value(true));
        waitFor(finance, task, "REVIEW");
        fetch(TASKS, legal).andExpect(jsonPath("$.data[0].canApprove").value(false));
        fetch(TASKS, staffOf(admin)).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void khongGiaoNguocKhongQuaHaiTangKhongQuaBaTaskCon() throws Exception {
        var parent = propose(finance, departments[0], null);
        send(finance, parent, "dispatches", "").andExpect(status().isOk());
        waitFor(finance, parent, "REVIEW");

        create(legal, departments[1], parent).andExpect(jsonPath("$.error.code").value("assign_back"));
        var child = propose(legal, departments[2], parent);
        create(admin, departments[1], child).andExpect(jsonPath("$.error.code").value("too_deep"));
        propose(legal, departments[2], parent);
        propose(legal, departments[2], parent);
        create(legal, departments[2], parent).andExpect(jsonPath("$.error.code").value("too_many_children"));

        send(legal, parent, "results", "{\"content\":\"xong\"}").andExpect(status().isOk());
        send(finance, parent, "reviews", "{\"decision\":\"APPROVE\"}")
                .andExpect(jsonPath("$.error.code").value("children_open"));
    }

    @Test
    void congTyKhacKhongThayTask() throws Exception {
        var task = propose(admin, departments[0], null);
        var other = register(newEmail());

        fetch(TASKS + "/" + task, other).andExpect(status().isNotFound());
        send(other, task, "dispatches", "").andExpect(status().isNotFound());
    }

    @Test
    void aiThieuDuLieuThiHoiRoiChayTiepKhiCoTraLoi() throws Exception {
        var question = new AiClient.WorkQuestion("Giấy phép còn hạn đến khi nào?", null);
        when(aiClient.workPackage(any()))
                .thenReturn(packageOf(List.of(question), List.of()), packageOf(List.of(), List.of()));
        var task = propose(admin, departments[0], null);
        send(admin, task, "dispatches", "").andExpect(status().isOk());
        waitFor(legal, task, "NEEDS_ANSWER");

        send(legal, task, "messages", "{\"content\":\"Đến hết 2028\"}").andExpect(status().isOk());

        waitFor(legal, task, "REVIEW");
        fetch(TASKS + "/" + task, legal)
                .andExpect(jsonPath("$.data.aiMode").value("MOCK"))
                .andExpect(jsonPath("$.data.workPackage.checklist[0].text").value("Đăng ký doanh nghiệp"));
    }

    @Test
    void aiLoiThiTaskSangLoiVaChayLaiDuoc() throws Exception {
        when(aiClient.workPackage(any()))
                .thenThrow(new AiException("Chưa kết nối được dịch vụ AI.", null, true))
                .thenReturn(packageOf(List.of(), List.of()));
        var task = propose(admin, departments[0], null);
        send(admin, task, "dispatches", "").andExpect(status().isOk());
        waitFor(admin, task, "FAILED");
        fetch(TASKS + "/" + task, admin)
                .andExpect(jsonPath("$.data.failureReason").value("Chưa kết nối được dịch vụ AI."));

        send(legal, task, "runs", "").andExpect(status().isOk());

        waitFor(admin, task, "REVIEW");
        // Đang chờ duyệt vẫn chạy lại được, bản trước còn trong lịch sử.
        send(legal, task, "runs", "").andExpect(status().isOk());
        waitFor(admin, task, "REVIEW");
        fetch(TASKS + "/" + task + "/runs", admin).andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void aiChiDeXuatTaskConChoPhongKhac() throws Exception {
        var financeCode = read(fetch("/api/v1/departments", admin), "$.data[1].code").toString();
        var proposal = new AiClient.WorkProposal(financeCode, "Bảo lãnh", "Xin bảo lãnh dự thầu.");
        when(aiClient.workPackage(any())).thenReturn(packageOf(List.of(), List.of(proposal)));
        var task = propose(admin, departments[0], null);
        send(admin, task, "dispatches", "").andExpect(status().isOk());
        waitFor(admin, task, "REVIEW");

        fetch(TASKS, finance).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("PROPOSED"))
                .andExpect(jsonPath("$.data[0].parentId").value(task))
                .andExpect(jsonPath("$.data[0].canApprove").value(false));
    }

    /** Phòng được đọc ca trượt thì nhận ca giúp được cho việc soạn. Thua giá không né được bằng hồ sơ. */
    @Test
    void chiPhongDuocDocCaTruotMoiNhanVaKhongNhanCaThuaGia() throws Exception {
        insertLossCase("Thiếu hợp đồng", null);
        insertLossCase("Thua giá", "PRICE");

        assertThat(lossCasesSentTo(departments[0])).isEmpty();

        var agent = """
                {"name":"Pháp lý","icon":"shield","description":"Hồ sơ pháp lý","actions":["A02"],"rules":"",
                 "dataScopes":["LOSS_CASES"],"tools":["FIND_LOSS_CASES"],"steps":["USE_TOOLS"],"enabled":true}
                """;
        mvc.perform(json(put("/api/v1/agents/" + departments[0]), agent).header("Authorization", admin))
                .andExpect(status().isOk());

        assertThat(lossCasesSentTo(departments[0])).contains("Thiếu hợp đồng").doesNotContain("Thua giá");
    }

    private void insertLossCase(String title, String cause) {
        jdbc.update("""
                insert into loss_case (id, company_id, title, category, reason, lesson, created_at, cause)
                values (?, ?, ?, 'Phần mềm', 'Thiếu', 'Đủ', ?, ?)
                """, UUID.randomUUID(), ExplanationTest.companyOf(admin), title, Timestamp.from(Instant.now()), cause);
    }

    /** Gửi một task cho phòng rồi trả tên các ca trượt đã đưa cho AiClient. */
    private List<String> lossCasesSentTo(String department) throws Exception {
        clearInvocations(aiClient);
        var task = propose(admin, department, null);
        send(admin, task, "dispatches", "").andExpect(status().isOk());
        waitFor(admin, task, "REVIEW");
        var sent = ArgumentCaptor.forClass(WorkPackageInput.class);
        verify(aiClient).workPackage(sent.capture());
        return sent.getValue().lossCases().stream().map(c -> ((RelevantCase) c).title()).toList();
    }

    private static AiClient.WorkResult packageOf(
            List<AiClient.WorkQuestion> missing, List<AiClient.WorkProposal> proposals) {
        var item = new AiClient.WorkItem("Đăng ký doanh nghiệp", false, null);
        return new AiClient.WorkResult(
                AiMode.MOCK, "Bản nháp", List.of(item), List.of(), missing, proposals, List.of());
    }

    private void waitFor(String token, String task, String expected) throws Exception {
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        var seen = "";
        while (!seen.equals(expected) && System.nanoTime() < deadline) {
            Thread.sleep(50);
            seen = read(fetch(TASKS + "/" + task, token), "$.data.status").toString();
        }
        assertThat(seen).isEqualTo(expected);
    }

    private String leadOf(String department) throws Exception {
        var token = staffOf(admin);
        var id = read(fetch(ME, token), "$.data.id").toString();
        var body = "{\"role\":\"LEAD\",\"departmentId\":\"%s\"}".formatted(department);
        mvc.perform(json(patch("/api/v1/members/" + id), body).header("Authorization", admin))
                .andExpect(status().isOk());
        return token;
    }

    private ResultActions create(String token, String department, String parent) throws Exception {
        var body = """
                {"bidId":"%s","departmentId":"%s","parentId":%s,"title":"Việc","detail":"Chi tiết","actionCode":"A02"}
                """.formatted(bid, department, parent == null ? "null" : "\"" + parent + "\"");
        return mvc.perform(json(TASKS, body).header("Authorization", token));
    }

    private String propose(String token, String department, String parent) throws Exception {
        return read(create(token, department, parent).andExpect(status().isCreated()), "$.data.id").toString();
    }

    private ResultActions send(String token, String task, String action, String body) throws Exception {
        var request = post(TASKS + "/" + task + "/" + action);
        return mvc.perform((body.isEmpty() ? request : json(request, body)).header("Authorization", token));
    }
}
