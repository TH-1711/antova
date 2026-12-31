package vn.antova.bench;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import vn.antova.bench.BenchData.BenchSet;
import vn.antova.bench.BenchData.Case;
import vn.antova.bench.BenchData.Dossier;
import vn.antova.bench.BenchData.Requirement;
import vn.antova.bench.Grader.Verdict;

/** Kiểm phần đo và dữ liệu đo. Không đặt ngưỡng cho bộ chấm thật. */
class BenchTest {

    private final List<BenchSet> sets = BenchLoader.sets();

    @Test
    void boChamBaoDatHetThiCoDatSai() {
        var metrics = measure(fixed(Grader.PASSED));

        assertThat(metrics.falsePass()).isPositive()
                .isEqualTo(metrics.total() - metrics.conclusive() + countExpected(Grader.FAILED));
    }

    @Test
    void boChamBaoChuaRoHetThiKetLuanDungBangKhong() {
        var metrics = measure(fixed(Grader.UNCLEAR));

        assertThat(metrics.conclusive()).isPositive();
        assertThat(metrics.correct()).isZero();
        assertThat(metrics.falsePass()).isZero();
        assertThat(metrics.explained()).isEqualTo(metrics.unclear()).isEqualTo(metrics.total());
    }

    @Test
    void boChamTraDungDapAnThiSoDoHaiVaBaDatTron() {
        var metrics = measure(answerKey());

        assertThat(metrics.falsePass()).isZero();
        assertThat(metrics.correct()).isPositive().isEqualTo(metrics.conclusive());
        assertThat(metrics.explained()).isPositive().isEqualTo(metrics.unclear());
    }

    @Test
    void chuaRoKhongCoLyDoVaViecCanLamThiSoDoBaBangKhong() {
        var silent = measure(answering((dossier, r) -> new Verdict(r.id(), Grader.UNCLEAR, "", "")));
        var noAction = measure(answering((dossier, r) -> new Verdict(r.id(), Grader.UNCLEAR, "Lý do", "")));
        var noReason = measure(answering((dossier, r) -> new Verdict(r.id(), Grader.UNCLEAR, "", "Việc cần làm")));

        for (var metrics : List.of(silent, noAction, noReason)) {
            assertThat(metrics.unclear()).isPositive();
            assertThat(metrics.explained()).isZero();
        }
    }

    @Test
    void duSoCaVaSauNhom() {
        var samples = sets.stream().filter(BenchSet::sample).flatMap(s -> s.cases().stream()).toList();
        var variants = sets.stream().filter(s -> !s.sample()).toList();

        assertThat(samples).extracting(Case::expected).hasSize(12)
                .filteredOn(Grader.PASSED::equals).hasSize(7);
        assertThat(variants.stream().mapToInt(s -> s.cases().size()).sum()).isGreaterThanOrEqualTo(30);
        assertThat(variants).extracting(BenchSet::group).containsOnly(
                "sat_nguong", "sai_don_vi", "thieu", "mau_thuan", "nham_doi_tuong", "bay_llm")
                .contains("sat_nguong", "sai_don_vi", "thieu", "mau_thuan", "nham_doi_tuong", "bay_llm");
    }

    @Test
    void moiCaTroDungYeuCauCuaGoiVaCoMaRieng() {
        var requirements = BenchLoader.requirements();

        for (var set : sets) {
            assertThat(set.cases()).as(set.id()).isNotEmpty().allSatisfy(c -> {
                assertThat(requirements).containsKey(c.requirement());
                assertThat(requirements.get(c.requirement()).tenderId()).as(c.id())
                        .isEqualTo(set.dossier().tenderId());
                assertThat(c.expected()).isIn(Grader.PASSED, Grader.FAILED, Grader.UNCLEAR);
            });
        }
        assertThat(sets.stream().flatMap(s -> s.cases().stream()).map(Case::id)).doesNotHaveDuplicates();
    }

    @Test
    void cauTrichCuaFactCoTrongTrang() {
        for (var set : sets) {
            var documents = set.dossier().documents().stream()
                    .collect(Collectors.toMap(BenchData.Document::id, Function.identity()));
            assertThat(set.dossier().facts()).as(set.id()).allSatisfy(fact -> {
                var evidence = fact.evidence();
                assertThat(documents).containsKey(evidence.document());
                assertThat(documents.get(evidence.document()).pages())
                        .filteredOn(p -> p.page() == evidence.page())
                        .singleElement()
                        .satisfies(p -> assertThat(p.text()).contains(evidence.quote()));
            });
        }
    }

    @Test
    void cauTrichCuaYeuCauCoTrongTrang() {
        var transcript = BenchLoader.read(BenchLoader.SEED.resolve("do_luong/trich_hsmt.json"));

        for (Requirement r : BenchLoader.requirements().values()) {
            if (r.file().endsWith(".txt")) {
                var pages = BenchLoader.text(BenchLoader.SEED.resolve("hsmt").resolve(r.file())).split("\f", -1);
                assertThat(pages[r.page() - 1]).as(r.id()).contains(r.quote());
            } else {
                assertThat(transcript.valueStream()
                                .filter(p -> p.get("file").asString().equals(r.file())
                                        && p.get("page").asInt() == r.page())
                                .map(p -> p.get("text").asString()))
                        .as(r.id())
                        .singleElement()
                        .satisfies(text -> assertThat(text).contains(r.quote()));
            }
        }
    }

    @Test
    void duLieuBienTheGhiRoLaGia() {
        var folder = BenchLoader.SEED.resolve("do_luong");

        for (var name : List.of("mau", "bien_the")) {
            assertThat(BenchLoader.readAll(folder.resolve(name))).isNotEmpty().allSatisfy(node -> {
                assertThat(node.get("synthetic").asBoolean()).isTrue();
                assertThat(node.get("note").asString()).contains("DỮ LIỆU GIẢ");
            });
        }
    }

    private BenchReport.Metrics measure(Grader grader) {
        return BenchReport.Metrics.of(BenchReport.run(grader, sets, BenchLoader.requirements()));
    }

    private long countExpected(String status) {
        return sets.stream().flatMap(s -> s.cases().stream()).filter(c -> c.expected().equals(status)).count();
    }

    /** Bộ chấm giả trả đúng đáp án của từng ca, kèm lý do và việc cần làm. */
    private Grader answerKey() {
        var expected = new IdentityHashMap<Dossier, Map<String, String>>();
        sets.forEach(set -> expected.put(set.dossier(),
                set.cases().stream().collect(Collectors.toMap(Case::requirement, Case::expected))));
        return answering((dossier, r) ->
                new Verdict(r.id(), expected.get(dossier).get(r.id()), "Lý do", "Việc cần làm"));
    }

    private static Grader fixed(String status) {
        return answering((dossier, r) -> new Verdict(r.id(), status, "Lý do", "Việc cần làm"));
    }

    private static Grader answering(BiFunction<Dossier, Requirement, Verdict> answer) {
        return new Grader() {
            @Override
            public String name() {
                return "giả";
            }

            @Override
            public List<Verdict> grade(Dossier dossier, List<Requirement> requirements) {
                return requirements.stream().map(r -> answer.apply(dossier, r)).toList();
            }
        };
    }
}
