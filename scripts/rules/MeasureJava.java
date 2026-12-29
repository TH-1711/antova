import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.ToolProvider;

/** Đo hàm Java bằng bộ phân tích có sẵn trong JDK. Chạy thẳng: java MeasureJava.java [thư mục...]. */
public class MeasureJava {

    public static void main(String[] roots) throws IOException {
        var files = new ArrayList<Path>();
        for (var root : roots) {
            try (var paths = Files.walk(Path.of(root))) {
                paths.filter(p -> p.toString().endsWith(".java")).forEach(files::add);
            }
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            var task = (JavacTask) compiler.getTask(
                    null, manager, null, List.of("-proc:none"), null, manager.getJavaFileObjectsFromPaths(files));
            var trees = Trees.instance(task);
            for (var unit : task.parse()) {
                new MethodScanner(unit, trees).scan(unit, null);
            }
        }
    }

    private static class MethodScanner extends TreeScanner<Void, Void> {

        private final CompilationUnitTree unit;
        private final Trees trees;
        private int complexity;

        MethodScanner(CompilationUnitTree unit, Trees trees) {
            this.unit = unit;
            this.trees = trees;
        }

        @Override
        public Void visitMethod(MethodTree method, Void unused) {
            int outer = complexity;
            complexity = 1;
            super.visitMethod(method, unused);
            print(method);
            complexity = outer;
            return null;
        }

        private void print(MethodTree method) {
            var positions = trees.getSourcePositions();
            var lines = unit.getLineMap();
            long first = lines.getLineNumber(positions.getStartPosition(unit, method));
            long last = lines.getLineNumber(positions.getEndPosition(unit, method));
            System.out.println(String.join("\t", Path.of(unit.getSourceFile().toUri()).toString(),
                    String.valueOf(first), method.getName(), String.valueOf(last - first + 1), String.valueOf(complexity)));
        }

        @Override
        public Void visitIf(IfTree tree, Void unused) {
            complexity++;
            return super.visitIf(tree, unused);
        }

        @Override
        public Void visitConditionalExpression(ConditionalExpressionTree tree, Void unused) {
            complexity++;
            return super.visitConditionalExpression(tree, unused);
        }

        @Override
        public Void visitForLoop(ForLoopTree tree, Void unused) {
            complexity++;
            return super.visitForLoop(tree, unused);
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree tree, Void unused) {
            complexity++;
            return super.visitEnhancedForLoop(tree, unused);
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree tree, Void unused) {
            complexity++;
            return super.visitWhileLoop(tree, unused);
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree tree, Void unused) {
            complexity++;
            return super.visitDoWhileLoop(tree, unused);
        }

        @Override
        public Void visitCase(CaseTree tree, Void unused) {
            boolean isDefault = tree.getLabels().stream()
                    .anyMatch(label -> label.getKind() == Tree.Kind.DEFAULT_CASE_LABEL);
            complexity += isDefault ? 0 : 1;
            return super.visitCase(tree, unused);
        }

        @Override
        public Void visitBinary(BinaryTree tree, Void unused) {
            boolean branches = tree.getKind() == Tree.Kind.CONDITIONAL_AND || tree.getKind() == Tree.Kind.CONDITIONAL_OR;
            complexity += branches ? 1 : 0;
            return super.visitBinary(tree, unused);
        }
    }
}
