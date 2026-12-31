package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.account.service.AuthAttemptService;

/** Chặn thử đăng nhập và đăng ký quá nhiều lần, với đồng hồ giả. */
class AuthLimitTest extends ApiTestSupport {

    private static final String RIGHT = "matkhau123";
    private static final String WRONG = "saimatkhau";

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AuthAttemptService attemptService;

    /** Cắt về mili giây vì database không giữ được phần lẻ nhỏ hơn micro giây. */
    private final Instant start = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private final String address = newAddress();
    private final String email = newEmail();

    @BeforeEach
    void dungDongHo() {
        after(Duration.ZERO);
    }

    @Test
    void saiNamLanThiPhaiChoHet15Phut() throws Exception {
        register(email);
        failLogins(email, 5);

        login(email, RIGHT, address).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("too_many_logins"))
                .andExpect(jsonPath("$.error.message").value(containsString("sau 15 phút")))
                .andExpect(jsonPath("$.error.details").isArray());
        after(Duration.ofMinutes(15).minusSeconds(1));
        login(email.toUpperCase(), RIGHT, address).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.message").value(containsString("sau 1 phút")));
        after(Duration.ofMinutes(15));
        login(email, RIGHT, address).andExpect(status().isOk());
    }

    @Test
    void chuTaiKhoanODiaChiKhacVanDangNhapDuoc() throws Exception {
        register(email);
        failLogins(email, 5);
        login(email, RIGHT, address).andExpect(status().isTooManyRequests());
        login(email, RIGHT, newAddress()).andExpect(status().isOk());
    }

    @Test
    void emailCoVaKhongCoTaiKhoanBiChanGiongNhau() throws Exception {
        register(email);
        var unknown = newEmail();
        for (int i = 0; i < 6; i++) {
            var known = login(email, WRONG, address).andReturn().getResponse();
            var missing = login(unknown, WRONG, address).andReturn().getResponse();
            assertThat(known.getStatus()).isEqualTo(i < 5 ? 401 : 429);
            assertThat(missing.getStatus()).isEqualTo(known.getStatus());
            assertThat(missing.getContentAsString()).isEqualTo(known.getContentAsString());
        }
    }

    @Test
    void dangNhapDungKhongTinhLaMotLanSai() throws Exception {
        register(email);
        failLogins(email, 4);
        for (int i = 0; i < 6; i++) {
            login(email, RIGHT, address).andExpect(status().isOk());
        }
        failLogins(email, 1);
        login(email, RIGHT, address).andExpect(status().isTooManyRequests());
    }

    @Test
    void guiNhieuLanCungLucCungChiThuDuocNamMatKhau() throws Exception {
        Callable<Integer> attempt = () -> login(email, WRONG, address).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(12)) {
            var results = pool.invokeAll(IntStream.range(0, 12).mapToObj(i -> attempt).toList());
            int tried = 0;
            for (var result : results) {
                assertThat(result.get()).isIn(401, 429);
                tried += result.get() == 401 ? 1 : 0;
            }
            assertThat(tried).isEqualTo(5);
        }
    }

    @Test
    void dangKyToiDaNamLanMotGioTinhCaLanLoi() throws Exception {
        registerFrom(address, email).andExpect(status().isCreated());
        registerFrom(address, email).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Email này đã được đăng ký."));
        for (int i = 0; i < 3; i++) {
            registerFrom(address, newEmail()).andExpect(status().isCreated());
        }

        registerFrom(address, newEmail()).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("too_many_registrations"))
                .andExpect(jsonPath("$.error.message").value(containsString("sau 60 phút")));
        registerFrom(newAddress(), newEmail()).andExpect(status().isCreated());
        after(Duration.ofHours(1));
        registerFrom(address, newEmail()).andExpect(status().isCreated());
    }

    /** Header này ai cũng tự đặt được khi không chạy sau Vercel, nên không được dùng để né. */
    @Test
    void tuDatHeaderCuaVercelKhongNeDuocMuc() throws Exception {
        failLogins(email, 5);
        mvc.perform(json("/api/v1/auth/login", credentials(email, WRONG)).remoteAddress(address)
                        .header("x-vercel-forwarded-for", "203.0.113.9"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void dauVaoSaiVanBaoTungO() throws Exception {
        failLogins(email, 5);
        login("", "", address).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(2));
    }

    @Test
    void lanThuHetHanThiDuocXoa() throws Exception {
        failLogins(email, 1);
        var before = jdbc.queryForObject("select count(*) from auth_attempt", Integer.class);
        attemptService.deleteExpired();
        assertThat(before).isPositive();
        after(Duration.ofHours(2));
        attemptService.deleteExpired();
        assertThat(jdbc.queryForObject("select count(*) from auth_attempt", Integer.class)).isZero();
    }

    private void after(Duration elapsed) {
        doReturn(start.plus(elapsed)).when(clock).instant();
    }

    private void failLogins(String to, int times) throws Exception {
        for (int i = 0; i < times; i++) {
            login(to, WRONG, address).andExpect(status().isUnauthorized());
        }
    }

    private ResultActions login(String to, String password, String from) throws Exception {
        return mvc.perform(json("/api/v1/auth/login", credentials(to, password)).remoteAddress(from));
    }

    private ResultActions registerFrom(String from, String newAccount) throws Exception {
        return mvc.perform(json("/api/v1/auth/register", registration(newAccount)).remoteAddress(from));
    }

    private static String credentials(String to, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(to, password);
    }
}
