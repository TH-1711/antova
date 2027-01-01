"""In cấu trúc mã Python của ai-service ra JSON. Chạy: python dump_python.py ai-service/app."""

import ast
import json
import sys
from pathlib import Path

FUNCTIONS = (ast.FunctionDef, ast.AsyncFunctionDef)
VERBS = {"get", "post", "put", "patch", "delete"}


def text(node: ast.AST | None) -> str:
    return "" if node is None else ast.unparse(node)


def imports(tree: ast.Module) -> dict[str, str]:
    """Tên dùng trong file, trỏ tới đường dẫn chấm của thứ được import."""
    names = {}
    for node in ast.walk(tree):
        if isinstance(node, ast.ImportFrom) and node.module:
            names.update({a.asname or a.name: f"{node.module}.{a.name}" for a in node.names})
        elif isinstance(node, ast.Import):
            names.update({a.asname or a.name: a.name for a in node.names})
    return names


def router_prefixes(tree: ast.Module) -> dict[str, str]:
    prefixes = {"app": ""}
    for node in tree.body:
        if isinstance(node, ast.Assign) and text(node.value).startswith("APIRouter("):
            keywords = {k.arg: getattr(k.value, "value", "") for k in node.value.keywords}
            prefixes[text(node.targets[0])] = keywords.get("prefix", "")
    return prefixes


def route(node: ast.AST, prefixes: dict[str, str]) -> dict | None:
    for item in node.decorator_list:
        if not (isinstance(item, ast.Call) and isinstance(item.func, ast.Attribute)):
            continue
        owner = text(item.func.value)
        if item.func.attr in VERBS and owner in prefixes and item.args:
            return {"verb": item.func.attr.upper(), "path": prefixes[owner] + item.args[0].value}
    return None


def calls(node: ast.AST) -> list[str]:
    found = [text(n.func) for n in ast.walk(node) if isinstance(n, ast.Call)]
    return list(dict.fromkeys(name for name in found if "(" not in name))


def function(node: ast.AST, owner: str, prefixes: dict[str, str]) -> dict:
    arguments = [*node.args.posonlyargs, *node.args.args, *node.args.kwonlyargs]
    params = [
        f"{a.arg}: {text(a.annotation)}" if a.annotation else a.arg
        for a in arguments
        if a.arg not in ("self", "cls")
    ]
    return {
        "name": f"{owner}.{node.name}" if owner else node.name,
        "owner": owner,
        "line": node.lineno,
        "params": params,
        "returns": text(node.returns),
        "annotations": [f"@{text(d)}" for d in node.decorator_list],
        "doc": " ".join((ast.get_docstring(node) or "").split()),
        "calls": calls(node),
        "route": route(node, prefixes),
        "public": not node.name.startswith("_"),
    }


def describe(path: Path, root: Path) -> dict:
    tree = ast.parse(path.read_text(encoding="utf-8"), str(path))
    prefixes = router_prefixes(tree)
    functions, classes = [], []
    for node in tree.body:
        if isinstance(node, FUNCTIONS):
            functions.append(function(node, "", prefixes))
        elif isinstance(node, ast.ClassDef):
            bases = ", ".join(text(b) for b in node.bases)
            classes.append(f"class {node.name}({bases})" if bases else f"class {node.name}")
            functions += [function(n, node.name, prefixes) for n in node.body if isinstance(n, FUNCTIONS)]
    relative = path.relative_to(root.parent).with_suffix("")
    return {
        "module": ".".join(relative.parts),
        "file": str(path),
        "doc": " ".join((ast.get_docstring(tree) or "").split()),
        "classes": classes,
        "imports": imports(tree),
        "methods": functions,
    }


def main(root: str) -> None:
    base = Path(root)
    files = sorted(p for p in base.rglob("*.py") if p.name != "__init__.py")
    json.dump([describe(p, base) for p in files], sys.stdout, ensure_ascii=False)


main(sys.argv[1])
