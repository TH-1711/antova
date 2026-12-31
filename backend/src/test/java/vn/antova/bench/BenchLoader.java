package vn.antova.bench;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.bench.BenchData.BenchSet;
import vn.antova.bench.BenchData.Case;
import vn.antova.bench.BenchData.Dossier;
import vn.antova.bench.BenchData.Requirement;

/** Đọc dữ liệu đo từ seed/. Đường dẫn tính từ thư mục backend/, nơi Maven chạy test. */
final class BenchLoader {

    static final String SAMPLE = "mau";
    static final Path SEED = Path.of("..", "seed");
    private static final Path DATA = SEED.resolve("do_luong");

    private static final JsonMapper JSON = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private BenchLoader() {}

    /** Mọi yêu cầu theo ID: R01-R12 từ dap_an.json, L.. từ yeu_cau_bo_sung.json. */
    static Map<String, Requirement> requirements() {
        var all = new LinkedHashMap<String, Requirement>();
        for (var dossier : read(SEED.resolve("dap_an.json"))) {
            var tender = dossier.get("tender_id").asString();
            for (var node : dossier.get("requirements")) {
                put(all, fromAnswerKey(tender, node));
            }
        }
        for (var node : read(DATA.resolve("yeu_cau_bo_sung.json"))) {
            put(all, JSON.treeToValue(node, Requirement.class));
        }
        return all;
    }

    /** Ca mẫu trước, ca biến thể sau, mỗi loại theo tên file. */
    static List<BenchSet> sets() {
        var sets = new ArrayList<BenchSet>();
        var answers = sampleCases();
        for (var node : readAll(DATA.resolve("mau"))) {
            var id = node.get("id").asString();
            sets.add(new BenchSet(id, SAMPLE, dossier(node), answers.getOrDefault(id, List.of())));
        }
        for (var node : readAll(DATA.resolve("bien_the"))) {
            var cases = List.of(JSON.treeToValue(node.get("cases"), Case[].class));
            sets.add(new BenchSet(node.get("id").asString(), node.get("group").asString(), dossier(node), cases));
        }
        return sets;
    }

    static List<JsonNode> readAll(Path directory) {
        try (var files = Files.list(directory)) {
            return files.filter(f -> f.toString().endsWith(".json")).sorted().map(BenchLoader::read).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonNode read(Path file) {
        return JSON.readTree(text(file));
    }

    static String text(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Dossier dossier(JsonNode node) {
        return JSON.treeToValue(node, Dossier.class);
    }

    /** Đáp án của ca mẫu chỉ ghi ở dap_an.json, không chép sang chỗ khác. */
    private static Map<String, List<Case>> sampleCases() {
        var cases = new LinkedHashMap<String, List<Case>>();
        for (var dossier : read(SEED.resolve("dap_an.json"))) {
            var list = new ArrayList<Case>();
            for (var result : dossier.get("results")) {
                var id = result.get("requirement_id").asString();
                list.add(new Case(id, id, result.get("status").asString(), result.get("reason").asString()));
            }
            cases.put(dossier.get("dossier_id").asString(), list);
        }
        return cases;
    }

    private static Requirement fromAnswerKey(String tender, JsonNode node) {
        var unit = node.get("unit").isNull() ? "" : " " + node.get("unit").asString();
        var condition = node.get("op").asString() + " " + node.get("threshold").asString() + unit;
        return new Requirement(
                node.get("id").asString(), tender, node.get("field").asString(), node.get("label").asString(),
                condition, node.get("file").asString(), node.get("page").asInt(), node.get("quote").asString());
    }

    private static void put(Map<String, Requirement> all, Requirement requirement) {
        if (all.put(requirement.id(), requirement) != null) {
            throw new IllegalStateException("Trùng ID yêu cầu: " + requirement.id());
        }
    }
}
