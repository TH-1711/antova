package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

/** Tải file minh chứng lên: loại file, kích thước, tên file. */
class CapabilityFileUploadTest extends CapabilityTestSupport {

    private static final int MAX_BYTES = 10 * 1024 * 1024;

    @Autowired
    Environment environment;

    @ParameterizedTest
    @CsvSource({
        "a.pdf, PDF, application/pdf",
        "A.PDF, PDF, application/pdf",
        "a.jpg, JPG, image/jpeg",
        "a.JpEg, JPG, image/jpeg",
        "a.png, PNG, image/png"
    })
    void nhanPdfJpgPngVaSuyContentTypeTuByteDau(String fileName, String type, String contentType) throws Exception {
        var content = bytes(head(type), 40);

        upload(register(newEmail()), fileName, content)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.fileName").value(fileName))
                .andExpect(jsonPath("$.data.contentType").value(contentType))
                .andExpect(jsonPath("$.data.sizeBytes").value(40))
                .andExpect(jsonPath("$.data.uploadedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.content").doesNotExist());
    }

    @Test
    void boQuaContentTypeMaClientGui() throws Exception {
        var token = register(newEmail());
        var file = new MockMultipartFile("file", "a.pdf", "text/html", pdf());

        mvc.perform(multipart(FILES).file(file).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.contentType").value("application/pdf"));
    }

    @ParameterizedTest
    @CsvSource({
        "virus.pdf, MZ",
        "trang.pdf, <html><script>alert(1)</script></html>",
        "cut.pdf, %PD",
        "chu.jpg, %PDF-1.7",
        "chu.png, %PDF-1.7",
        "a.exe, %PDF-1.7",
        "a.pdf.exe, %PDF-1.7",
        "khongduoi, %PDF-1.7"
    })
    void tuChoiFileGiaDangHoacSaiDuoi(String fileName, String text) throws Exception {
        upload(register(newEmail()), fileName, text.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_type_not_allowed"));
    }

    @Test
    void pngDoiDuoiThanhPdfThiBiTuChoi() throws Exception {
        var token = register(newEmail());
        upload(token, "anh.pdf", bytes(PNG_HEAD, 40))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_type_not_allowed"));
        fetch(FILES, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void fileRongThiBaoFileEmpty() throws Exception {
        upload(register(newEmail()), "a.pdf", new byte[0])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_empty"));
    }

    @Test
    void thieuTruongFileThiBao400() throws Exception {
        var token = register(newEmail());
        var other = new MockMultipartFile("upload", "a.pdf", "application/pdf", pdf());

        mvc.perform(multipart(FILES).header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(multipart(FILES).file(other).header("Authorization", token)).andExpect(status().isBadRequest());
    }

    @Test
    void dung10MbThiNhanConHonMotByteThi413() throws Exception {
        var token = register(newEmail());

        upload(token, "vua.pdf", bytes(PDF_HEAD, MAX_BYTES))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sizeBytes").value(MAX_BYTES));
        upload(token, "qua.pdf", bytes(PDF_HEAD, MAX_BYTES + 1))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.error.code").value("file_too_large"));
    }

    @Test
    void gioiHanMultipartCuaServerDuChoFile10Mb() {
        assertThat(DataSize.parse(environment.getRequiredProperty("spring.servlet.multipart.max-file-size")))
                .isEqualTo(DataSize.ofMegabytes(10));
        assertThat(DataSize.parse(environment.getRequiredProperty("spring.servlet.multipart.max-request-size")))
                .isEqualTo(DataSize.ofMegabytes(11));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../x.pdf", "C:\\x.pdf", "..\\..\\x.pdf", "/etc/x.pdf", "a/b\\x.pdf"})
    void boMoiPhanDuongDanTrongTenFile(String fileName) throws Exception {
        upload(register(newEmail()), fileName, pdf())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fileName").value("x.pdf"));
    }

    @Test
    void boKyTuDieuKhienVaGiuDauTiengViet() throws Exception {
        upload(register(newEmail()), "Hợp\r\n đồng\tsố\7 1.pdf", pdf())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fileName").value("Hợp đồngsố 1.pdf"));
    }

    @Test
    void tenQuaDaiThiCatCon200KyTuVaGiuDuoi() throws Exception {
        var result = upload(register(newEmail()), "ữ".repeat(300) + ".pdf", pdf()).andExpect(status().isCreated());

        String fileName = read(result, "$.data.fileName");
        assertThat(fileName).startsWith("ữữữ").endsWith(".pdf");
        assertThat(fileName.length()).isBetween(190, 200);
    }

    private static byte[] head(String type) {
        return switch (type) {
            case "PDF" -> PDF_HEAD;
            case "JPG" -> JPG_HEAD;
            default -> PNG_HEAD;
        };
    }
}
