package vn.antova.aihub.logic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.text.Texts;

/** Đọc ngưỡng tiền từ điều kiện của yêu cầu. Không chắc thì trả rỗng, không đoán. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ThresholdLogic {

    /**
     * ">=" hoặc "≥", một số kiểu Việt Nam, rồi đơn vị. Phần lẻ tối đa hai chữ số, vì "900,000" có thể là
     * chín trăm nghìn viết kiểu Anh, đọc nhầm thì ngưỡng nhỏ đi một nghìn lần.
     */
    private static final Pattern THRESHOLD =
            Pattern.compile("(?:>=|≥) ?(\\d{1,3}(?:\\.\\d{3})+|\\d+)(?:,(\\d{1,2}))? ?([^\\d\\s.,].*)");

    private static final Map<String, BigDecimal> UNITS = Map.of(
            "vnd", BigDecimal.ONE,
            "đồng", BigDecimal.ONE,
            "triệu đồng", BigDecimal.valueOf(1_000_000),
            "tỷ đồng", BigDecimal.valueOf(1_000_000_000));

    /** Ngưỡng tính bằng đồng. Đơn vị phải khớp trọn vẹn, nên điều kiện ghép nhiều ngưỡng cũng trả rỗng. */
    public Optional<BigDecimal> read(String condition) {
        var match = THRESHOLD.matcher(normalize(condition));
        if (!match.matches() || !UNITS.containsKey(match.group(3))) {
            return Optional.empty();
        }
        var decimals = match.group(2) == null ? "0" : match.group(2);
        var number = new BigDecimal(match.group(1).replace(".", "") + "." + decimals);
        return Optional.of(number.multiply(UNITS.get(match.group(3))).setScale(0, RoundingMode.CEILING))
                .filter(value -> value.signum() > 0);
    }

    /** Chữ thường, dấu tiếng Việt dựng sẵn, mỗi khoảng trắng một dấu cách, để so chữ không lệch. */
    static String normalize(String value) {
        var text = Normalizer.normalize(Texts.clean(value), Normalizer.Form.NFC);
        return text.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Z}]+", " ");
    }
}
