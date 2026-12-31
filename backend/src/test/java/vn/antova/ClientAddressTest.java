package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import vn.antova.common.web.ClientAddress;

/** Header của Vercel chỉ được tin khi cấu hình bật. */
class ClientAddressTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void sauVercelThiLayDiaChiTrongHeader() {
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("x-vercel-forwarded-for", "203.0.113.9");
        assertThat(new ClientAddress(true).of(request)).isEqualTo("203.0.113.9");
        assertThat(new ClientAddress(false).of(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void khongCoHeaderThiDungDiaChiKetNoi() {
        request.setRemoteAddr("10.0.0.1");
        assertThat(new ClientAddress(true).of(request)).isEqualTo("10.0.0.1");
    }
}
