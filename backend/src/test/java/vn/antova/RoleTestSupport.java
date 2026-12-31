package vn.antova;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hàm dùng chung của các test vai trò và mã mời. Không khai thêm bean hay cấu hình. */
abstract class RoleTestSupport extends CapabilityTestSupport {

    static final String ME = "/api/v1/auth/me";

    static String invitation(String email, String inviteCode, String companyName) {
        return """
                {"fullName":"Lan","email":"%s","password":"matkhau123","inviteCode":"%s","companyName":"%s"}
                """.formatted(email, inviteCode, companyName);
    }

    String inviteCodeOf(String admin) throws Exception {
        return read(fetch(ME, admin), "$.data.inviteCode");
    }

    /** Đăng ký bằng mã của admin, trả token của nhân viên. */
    String staffOf(String admin) throws Exception {
        var request = json("/api/v1/auth/register", invitation(newEmail(), inviteCodeOf(admin), ""));
        return "Bearer " + read(mvc.perform(request).andExpect(status().isCreated()), "$.data.token");
    }
}
