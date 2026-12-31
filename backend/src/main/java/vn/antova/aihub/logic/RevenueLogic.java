package vn.antova.aihub.logic;

import static vn.antova.aihub.logic.ThresholdLogic.normalize;

import java.time.LocalDate;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;

/** Yêu cầu và mục năng lực có chắc chắn nói cùng một con số doanh thu không. Còn nghi ngờ thì không so. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class RevenueLogic {

    private static final String YEARS =
            "\\(?(?:19|20)\\d{2}(?: ?(?:-|–|,|và|đến) ?(?:19|20)\\d{2})*\\)?";

    /** Danh sách cho phép: cả tên chỉ gồm các cụm này. Tên lạ là con số khác, như lợi nhuận hay dự kiến. */
    private static final Pattern GENERAL_NAME = Pattern.compile(
            "(?:\\[mẫu] )?(?:yêu cầu |về |giá trị |mức )*doanh thu"
                    + "(?: tối thiểu| bình quân| trung bình| hằng năm| hàng năm| của nhà thầu|(?: của)? công ty"
                    + "|(?: trong)? \\d{1,2} năm(?: gần nhất| gần đây)?|(?: năm)? " + YEARS + "| năm"
                    + "| \\(không bao gồm thuế (?:vat|gtgt)\\))*");

    /** Cụm trong tên hay câu trích cho thấy yêu cầu tính cộng dồn, theo từng năm hoặc theo lĩnh vực riêng. */
    private static final Pattern NARROWED = Pattern.compile(
            "tổng|từ |lĩnh vực|hoạt động|mỗi năm|từng năm|các năm|(?:hai|ba|bốn|năm) năm");

    private static final Pattern YEAR = Pattern.compile("(?<!\\d)(?:19|20)\\d{2}(?!\\d)");
    private static final Pattern LENGTH = Pattern.compile("(?<!\\d)\\d{1,2}(?= năm)");

    boolean isGeneral(String name) {
        return GENERAL_NAME.matcher(normalize(name)).matches();
    }

    /** Lý do không so được. Rỗng khi hai bên cùng cách tính và cùng kỳ. */
    Optional<String> doubt(RequirementResponse r, String itemName, LocalDate today) {
        var asked = normalize(r.name() + " | " + r.quote());
        var item = normalize(itemName);
        if (!isGeneral(itemName)) {
            return Optional.of("Chưa chắc mục doanh thu của bạn là doanh thu chung của công ty, bạn cần tự đối chiếu");
        }
        if (NARROWED.matcher(asked).find()) {
            return Optional.of("Yêu cầu có cách tính doanh thu riêng, bạn cần tự đối chiếu");
        }
        boolean average = saysAverage(asked);
        if (average != saysAverage(item) || !average && (coversManyYears(asked) || coversManyYears(item))) {
            return Optional.of("Chưa chắc yêu cầu và mục doanh thu cùng tính bình quân hay cùng tính một năm");
        }
        return samePeriod(asked, item, today)
                ? Optional.empty()
                : Optional.of("Chưa chắc yêu cầu và mục doanh thu nói cùng các năm");
    }

    static boolean saysAverage(String text) {
        return text.contains("bình quân") || text.contains("trung bình");
    }

    private static boolean coversManyYears(String text) {
        return text.contains("hằng năm") || text.contains("hàng năm")
                || lengths(text).stream().anyMatch(length -> length != 1);
    }

    private static boolean samePeriod(String asked, String item, LocalDate today) {
        var askedLengths = lengths(asked);
        return sameYears(numbers(YEAR, asked), numbers(YEAR, item), today)
                && (askedLengths.isEmpty() || askedLengths.equals(lengths(item)));
    }

    /** Yêu cầu không nói năm thì mục có ghi năm phải là số liệu của năm nay hoặc năm trước. */
    private static boolean sameYears(TreeSet<Integer> asked, TreeSet<Integer> item, LocalDate today) {
        if (asked.isEmpty()) {
            return item.isEmpty() || item.last() >= today.getYear() - 1 && item.last() <= today.getYear();
        }
        return !item.isEmpty() && asked.first().equals(item.first()) && asked.last().equals(item.last());
    }

    /** Số năm của kỳ tính, từ "3 năm" và từ khoảng "2023-2025". Hai nguồn khác nhau thì có hai số. */
    private static TreeSet<Integer> lengths(String text) {
        var lengths = numbers(LENGTH, text);
        var years = numbers(YEAR, text);
        if (!years.isEmpty()) {
            lengths.add(years.last() - years.first() + 1);
        }
        return lengths;
    }

    private static TreeSet<Integer> numbers(Pattern pattern, String text) {
        return pattern.matcher(text).results()
                .map(match -> Integer.valueOf(match.group()))
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
