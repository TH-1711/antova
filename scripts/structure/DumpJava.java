import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreeScanner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.tools.ToolProvider;

/** In cấu trúc mã Java ra JSON bằng bộ phân tích có sẵn trong JDK. Chạy: java DumpJava.java [thư mục]. */
public class DumpJava {

    private static DocTrees trees;

    public static void main(String[] args) throws IOException {
        List<Path> files;
        try (var paths = Files.walk(Path.of(args[0]))) {
            files = paths.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        var types = new ArrayList<Object>();
        try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            var task = (JavacTask) compiler.getTask(
                    null, manager, null, List.of("-proc:none"), null, manager.getJavaFileObjectsFromPaths(files));
            trees = DocTrees.instance(task);
            for (var unit : task.parse()) {
                for (var type : unit.getTypeDecls()) {
                    if (type instanceof ClassTree declared) {
                        types.add(describe(unit, declared));
                    }
                }
            }
        }
        System.out.println(Json.write(types));
    }

    private static Map<String, Object> describe(CompilationUnitTree unit, ClassTree type) {
        var path = TreePath.getPath(unit, type);
        var fieldTypes = new HashMap<String, String>();
        var fields = new ArrayList<Object>();
        var nested = new ArrayList<Object>();
        for (var member : type.getMembers()) {
            if (member instanceof VariableTree field) {
                fieldTypes.put(field.getName().toString(), simple(field.getType()));
                fields.add(field.getType() + " " + field.getName());
            } else if (member instanceof ClassTree inner) {
                nested.add(inner.getKind().name().toLowerCase() + " " + inner.getSimpleName());
            }
        }
        var methods = type.getMembers().stream()
                .filter(MethodTree.class::isInstance)
                .map(m -> method(unit, new TreePath(path, m), fieldTypes))
                .toList();
        var out = new LinkedHashMap<String, Object>();
        out.put("name", type.getSimpleName().toString());
        out.put("package", String.valueOf(unit.getPackageName()));
        out.put("file", Path.of(unit.getSourceFile().toUri()).toString());
        out.put("line", line(unit, type));
        out.put("type", type.getKind().name().toLowerCase());
        out.put("annotations", type.getModifiers().getAnnotations().stream().map(String::valueOf).toList());
        out.put("parents", parents(type));
        out.put("doc", doc(path));
        out.put("fields", fields);
        out.put("nested", nested);
        out.put("methods", methods);
        return out;
    }

    private static List<String> parents(ClassTree type) {
        var out = new ArrayList<String>();
        if (type.getExtendsClause() != null) {
            out.add(type.getExtendsClause().toString());
        }
        type.getImplementsClause().forEach(t -> out.add(t.toString()));
        return out;
    }

    private static Map<String, Object> method(
            CompilationUnitTree unit, TreePath path, Map<String, String> fieldTypes) {
        var method = (MethodTree) path.getLeaf();
        var calls = new Calls(new HashMap<>(fieldTypes));
        method.getParameters().forEach(p -> calls.scan(p, null));
        calls.scan(method.getBody(), null);
        var returns = method.getReturnType() == null ? "" : method.getReturnType().toString();
        var out = new LinkedHashMap<String, Object>();
        out.put("name", method.getName().toString());
        out.put("line", line(unit, method));
        out.put("params", method.getParameters().stream().map(p -> p.getType() + " " + p.getName()).toList());
        out.put("paramTypes", method.getParameters().stream().map(p -> simple(p.getType())).toList());
        out.put("returns", returns);
        out.put("annotations", method.getModifiers().getAnnotations().stream().map(String::valueOf).toList());
        out.put("public", method.getModifiers().getFlags().toString().contains("public"));
        out.put("doc", doc(path));
        out.put("calls", calls.found);
        out.put("strings", calls.paths);
        out.put("publishes", calls.published);
        return out;
    }

    private static long line(CompilationUnitTree unit, Tree tree) {
        return unit.getLineMap().getLineNumber(trees.getSourcePositions().getStartPosition(unit, tree));
    }

    private static String doc(TreePath path) {
        var comment = trees.getDocComment(path);
        return comment == null ? "" : comment.strip().replaceAll("\\s+", " ");
    }

    /** Tên kiểu không kèm package và tham số generic. */
    private static String simple(Tree type) {
        if (type == null) {
            return "";
        }
        var text = type.toString().replaceAll("<.*", "");
        return text.substring(text.lastIndexOf('.') + 1);
    }

    /** Gom lời gọi trong thân hàm: kiểu của đối tượng được gọi (rỗng là chính lớp đó) và tên hàm. */
    private static class Calls extends TreeScanner<Void, Void> {

        final Map<String, String> variables;
        final List<Map<String, String>> found = new ArrayList<>();
        final List<String> paths = new ArrayList<>();
        final List<String> published = new ArrayList<>();

        Calls(Map<String, String> variables) {
            this.variables = variables;
        }

        @Override
        public Void visitVariable(VariableTree node, Void unused) {
            var type = simple(node.getType());
            if (type.isEmpty() && node.getInitializer() instanceof NewClassTree created) {
                type = simple(created.getIdentifier());
            }
            variables.put(node.getName().toString(), type);
            return super.visitVariable(node, unused);
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
            var select = node.getMethodSelect();
            if (select instanceof IdentifierTree self) {
                add("", self.getName().toString());
            } else if (select instanceof MemberSelectTree member) {
                target(member.getExpression(), member.getIdentifier().toString());
                if (member.getIdentifier().contentEquals("publishEvent")) {
                    node.getArguments().stream()
                            .filter(NewClassTree.class::isInstance)
                            .forEach(a -> published.add(simple(((NewClassTree) a).getIdentifier())));
                }
            }
            return super.visitMethodInvocation(node, unused);
        }

        @Override
        public Void visitMemberReference(MemberReferenceTree node, Void unused) {
            target(node.getQualifierExpression(), node.getName().toString());
            return super.visitMemberReference(node, unused);
        }

        @Override
        public Void visitLiteral(LiteralTree node, Void unused) {
            if (node.getValue() instanceof String text && text.startsWith("/v1/")) {
                paths.add(text);
            }
            return super.visitLiteral(node, unused);
        }

        private void target(ExpressionTree receiver, String name) {
            var text = receiver.toString();
            if (text.equals("this")) {
                add("", name);
                return;
            }
            var key = text.startsWith("this.") ? text.substring(5) : text;
            if (variables.containsKey(key)) {
                add(variables.get(key), name);
            } else if (key.matches("[A-Z]\\w*")) {
                add(key, name);
            }
        }

        private void add(String type, String name) {
            var call = Map.of("type", type, "name", name);
            if (!found.contains(call)) {
                found.add(call);
            }
        }
    }

    /** Ghi JSON tối thiểu, để không phải thêm thư viện. */
    private static final class Json {

        static String write(Object value) {
            var out = new StringBuilder();
            append(out, value);
            return out.toString();
        }

        private static void append(StringBuilder out, Object value) {
            if (value instanceof Map<?, ?> map) {
                out.append('{');
                map.forEach((k, v) -> {
                    append(out, String.valueOf(k));
                    out.append(':');
                    append(out, v);
                    out.append(',');
                });
                close(out, '}');
            } else if (value instanceof List<?> list) {
                out.append('[');
                list.forEach(item -> {
                    append(out, item);
                    out.append(',');
                });
                close(out, ']');
            } else if (value instanceof String text) {
                quote(out, text);
            } else {
                out.append(value);
            }
        }

        private static void close(StringBuilder out, char end) {
            if (out.charAt(out.length() - 1) == ',') {
                out.setLength(out.length() - 1);
            }
            out.append(end);
        }

        private static void quote(StringBuilder out, String text) {
            out.append('"');
            for (char c : text.toCharArray()) {
                if (c == '"' || c == '\\') {
                    out.append('\\').append(c);
                } else if (c < 0x20) {
                    out.append(String.format("\\u%04x", (int) c));
                } else {
                    out.append(c);
                }
            }
            out.append('"');
        }
    }
}
