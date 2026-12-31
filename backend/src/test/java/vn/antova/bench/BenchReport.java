package vn.antova.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import vn.antova.bench.BenchData.BenchSet;
import vn.antova.bench.BenchData.Case;
import vn.antova.bench.BenchData.Requirement;
import vn.antova.bench.Grader.Verdict;

/** Chạy một bộ chấm trên mọi ca rồi tính ba số đo. Không có con số "độ chính xác" chung. */
final class BenchReport {

    record Outcome(String group, Case test, Verdict verdict) {

        boolean falsePass() {
            return !test.expected().equals(Grader.PASSED) && verdict.status().equals(Grader.PASSED);
        }

        boolean conclusive() {
            return !test.expected().equals(Grader.UNCLEAR);
        }

        boolean correct() {
            return test.expected().equals(verdict.status());
        }

        boolean unclear() {
            return verdict.status().equals(Grader.UNCLEAR);
        }

        boolean explained() {
            return unclear() && filled(verdict.reason()) && filled(verdict.action());
        }

        private static boolean filled(String text) {
            return text != null && !text.isBlank();
        }
    }

    /** correct trên conclusive là số đo 2, explained trên unclear là số đo 3. */
    record Metrics(int total, long falsePass, long correct, long conclusive, long explained, long unclear) {

        static Metrics of(List<Outcome> outcomes) {
            return new Metrics(
                    outcomes.size(),
                    count(outcomes, Outcome::falsePass),
                    count(outcomes, o -> o.conclusive() && o.correct()),
                    count(outcomes, Outcome::conclusive),
                    count(outcomes, Outcome::explained),
                    count(outcomes, Outcome::unclear));
        }

        private static long count(List<Outcome> outcomes, Predicate<Outcome> rule) {
            return outcomes.stream().filter(rule).count();
        }
    }

    private BenchReport() {}

    static List<Outcome> run(Grader grader, List<BenchSet> sets, Map<String, Requirement> requirements) {
        var outcomes = new ArrayList<Outcome>();
        for (var set : sets) {
            var asked = set.cases().stream().map(c -> requirements.get(c.requirement())).toList();
            var verdicts = grader.grade(set.dossier(), asked).stream()
                    .collect(Collectors.toMap(Verdict::requirementId, Function.identity()));
            for (var test : set.cases()) {
                var verdict = verdicts.get(test.requirement());
                if (verdict == null) {
                    throw new IllegalStateException(grader.name() + " không trả kết luận cho " + test.requirement()
                            + " của bộ " + set.id());
                }
                var id = set.sample() ? set.id() + "/" + test.id() : test.id();
                var named = new Case(id, test.requirement(), test.expected(), test.why());
                outcomes.add(new Outcome(set.group(), named, verdict));
            }
        }
        return outcomes;
    }

    static String format(Grader grader, List<Outcome> outcomes) {
        var out = new StringBuilder("BỘ CHẤM: " + grader.name() + "\n");
        section(out, "CA MẪU", outcomes.stream().filter(o -> o.group().equals(BenchLoader.SAMPLE)).toList());
        var variants = outcomes.stream().filter(o -> !o.group().equals(BenchLoader.SAMPLE)).toList();
        section(out, "BIẾN THỂ (dữ liệu giả)", variants);
        out.append("\nSố ca biến thể theo nhóm:\n");
        variants.stream()
                .collect(Collectors.groupingBy(Outcome::group, TreeMap::new, Collectors.counting()))
                .forEach((group, count) -> out.append("  %-16s %d%n".formatted(group, count)));
        return out.toString();
    }

    private static void section(StringBuilder out, String title, List<Outcome> outcomes) {
        var m = Metrics.of(outcomes);
        out.append("\n== %s: %d ca%n".formatted(title, m.total()));
        out.append("1. Số lần báo đạt sai: %d%n".formatted(m.falsePass()));
        out.append("2. Kết luận đúng trên ca kết luận được: %s%n".formatted(ratio(m.correct(), m.conclusive())));
        out.append("3. chua_ro có lý do và việc cần làm: %s%n".formatted(ratio(m.explained(), m.unclear())));
        var generic = outcomes.stream()
                .filter(o -> o.explained() && o.verdict().action().equals(CurrentRuleGrader.GENERIC_ACTION))
                .count();
        if (generic > 0) {
            out.append("   (trong đó %d ca việc cần làm chỉ là câu chung \"%s\")%n"
                    .formatted(generic, CurrentRuleGrader.GENERIC_ACTION));
        }
        var wrong = outcomes.stream().filter(o -> !o.correct()).toList();
        out.append("Ca sai (%d), dạng mã: đáp án -> máy báo%n".formatted(wrong.size()));
        wrong.forEach(o -> out.append("  %s: %s -> %s%s%n".formatted(
                o.test().id(), o.test().expected(), o.verdict().status(), o.falsePass() ? "  [ĐẠT SAI]" : "")));
    }

    private static String ratio(long part, long whole) {
        return whole == 0 ? "không có ca nào" : "%d%% (%d/%d)".formatted(part * 100 / whole, part, whole);
    }
}
