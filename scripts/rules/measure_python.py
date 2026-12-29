"""Đo hàm Python bằng thư viện chuẩn. Chạy: python measure_python.py [thư mục...]."""

import ast
import sys
from pathlib import Path

FUNCTIONS = (ast.FunctionDef, ast.AsyncFunctionDef)
BRANCHES = (ast.If, ast.IfExp, ast.For, ast.AsyncFor, ast.While, ast.match_case)


def branches(node: ast.AST) -> int:
    """Số nhánh trong node, không tính hàm lồng bên trong vì hàm đó được đo riêng."""
    total = 0
    for child in ast.iter_child_nodes(node):
        if isinstance(child, FUNCTIONS):
            continue
        if isinstance(child, BRANCHES):
            total += 1
        elif isinstance(child, ast.BoolOp):
            total += len(child.values) - 1
        elif isinstance(child, ast.comprehension):
            total += 1 + len(child.ifs)
        total += branches(child)
    return total


def main(roots: list[str]) -> None:
    for path in (p for root in roots for p in Path(root).rglob("*.py")):
        for node in ast.walk(ast.parse(path.read_text(encoding="utf-8"), str(path))):
            if isinstance(node, FUNCTIONS):
                first = min([node.lineno, *(d.lineno for d in node.decorator_list)])
                print(path, first, node.name, node.end_lineno - first + 1, 1 + branches(node), sep="\t")


main(sys.argv[1:])
