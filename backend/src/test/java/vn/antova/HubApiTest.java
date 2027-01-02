package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Tạo Hub, đọc đội và danh sách Hub. */
class HubApiTest extends HubTestSupport {

    @Test
    void chuaTaoHubThiDocDoiTuCauHinhMau() throws Exception {
        fetch(HUBS + "/" + bid, admin)
                .andExpect(jsonPath("$.data.created").value(false))
                .andExpect(jsonPath("$.data.members.length()").value(8))
                .andExpect(jsonPath("$.data.members[0].inTeam").value(true));
        fetch(HUBS + "/templates", admin)
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].departmentCodes.length()").value(8));
    }

    @Test
    void chiTaoHubChoGoiDangSoanVaChiTaoMotLan() throws Exception {
        var body = hubBody(bid, departments.get(0), departments.get(1));

        createHub(legal, body).andExpect(status().isForbidden());
        createHub(admin, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.created").value(true))
                .andExpect(jsonPath("$.data.members.length()").value(2));
        createHub(admin, body).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("hub_exists"));

        var other = anotherBid();
        move(other, "SAVED");
        createHub(admin, hubBody(other, departments.get(0))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("not_preparing"));
    }

    @Test
    void nguoiDaiDienPhaiThuocPhongVaDoiKhongDuocTrong() throws Exception {
        var wrong = """
                {"bidId":"%s","agents":[{"departmentId":"%s","config":%s}]}
                """.formatted(bid, departments.get(0), config("Agent", idOf(finance)));

        createHub(admin, wrong).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("owner_not_in_department"));
        createHub(admin, "{\"bidId\":\"%s\",\"agents\":[]}".formatted(bid)).andExpect(status().isBadRequest());
        createHub(admin, hubBody(bid, departments.get(0), departments.get(0))).andExpect(status().isBadRequest());
        fetch(HUBS + "/" + bid, admin).andExpect(jsonPath("$.data.created").value(false));
    }

    @Test
    void suaMauKhongDoiHubDaTao() throws Exception {
        var url = "/api/v1/agents/" + departments.get(0);
        mvc.perform(json(put(url), config("Mẫu trước", null)).header("Authorization", admin))
                .andExpect(status().isOk());
        createHub(admin, hubBody(bid, departments.get(0))).andExpect(status().isCreated());

        mvc.perform(json(put(url), config("Mẫu sau", null)).header("Authorization", admin))
                .andExpect(status().isOk());

        fetch(HUBS + "/" + bid, admin).andExpect(jsonPath("$.data.members[0].agent.name").value("Mẫu trước"));
    }

    @Test
    void congTyKhacNhan404() throws Exception {
        var other = register(newEmail());

        fetch(HUBS + "/" + bid, other).andExpect(status().isNotFound());
        createHub(other, hubBody(bid, departments.get(0))).andExpect(status().isNotFound());
        fetch(HUBS, other).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void danhSachHubDemTaskNguoiGoiXemDuoc() throws Exception {
        var other = anotherBid();
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        taskId(admin, bid, departments.get(0));
        taskId(admin, bid, departments.get(1));

        fetch(HUBS, admin)
                .andExpect(jsonPath("$.meta.total").value(2))
                .andExpect(jsonPath("$.data[?(@.bid.id=='%s')].created".formatted(bid)).value(true))
                .andExpect(jsonPath("$.data[?(@.bid.id=='%s')].agents".formatted(bid)).value(2))
                .andExpect(jsonPath("$.data[?(@.bid.id=='%s')].tasks.PROPOSED".formatted(bid)).value(2))
                .andExpect(jsonPath("$.data[?(@.bid.id=='%s')].created".formatted(other)).value(false));
        fetch(HUBS, legal)
                .andExpect(jsonPath("$.data[?(@.bid.id=='%s')].tasks.PROPOSED".formatted(bid)).value(1));
        mvc.perform(post(HUBS + "/" + bid).header("Authorization", admin)).andExpect(status().is4xxClientError());
    }
}
