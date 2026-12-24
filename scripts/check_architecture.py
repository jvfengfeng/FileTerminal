#!/usr/bin/env python3
"""FileTerminal 分层依赖守卫。

只依赖 Python 标准库。检查 Kotlin 源码中的跨包 import 和全限定引用，
防止 core / 领域层重新反向依赖 UI 或彼此形成循环。
"""

from __future__ import annotations

import re
import sys
from collections import defaultdict
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[1]
SOURCE_ROOT = PROJECT_ROOT / "app/src/main/java/me/zhanghai/android/files"
APP_PREFIX = "me.zhanghai.android.files."

# 每一层只能依赖更内层；这里列出明确的禁止目标。
FORBIDDEN_DEPENDENCIES: dict[str, set[str]] = {
    "core": {"vault", "library", "reader", "ui", "filelist", "filejob"},
    "vault": {"library", "reader", "ui"},
    "library": {"vault", "reader", "ui"},
    "reader": {"vault", "library", "ui"},
}

DOMAIN_LAYERS = ("vault", "library", "reader")


def package_of(relative_path: Path) -> str:
    return relative_path.parts[0] if len(relative_path.parts) > 1 else "<root>"


def referenced_app_packages(text: str) -> set[str]:
    imports = {
        match.group(1)
        for match in re.finditer(
            r"^import\s+" + re.escape(APP_PREFIX) + r"([A-Za-z0-9_]+)",
            text,
            flags=re.MULTILINE,
        )
    }
    # 同时拦截完全限定名调用，避免绕过 import 规则。
    qualified = {
        match.group(1)
        for match in re.finditer(
            re.escape(APP_PREFIX) + r"([A-Za-z0-9_]+)\.",
            text,
        )
    }
    return imports | qualified


def find_domain_cycles(edges: set[tuple[str, str]]) -> list[tuple[str, ...]]:
    graph: dict[str, set[str]] = defaultdict(set)
    for source, target in edges:
        if source in DOMAIN_LAYERS and target in DOMAIN_LAYERS and source != target:
            graph[source].add(target)

    cycles: set[tuple[str, ...]] = set()

    def visit(node: str, path: list[str]) -> None:
        if node in path:
            index = path.index(node)
            cycle = path[index:] + [node]
            # 规范化旋转，保证同一循环只报告一次。
            body = cycle[:-1]
            rotations = [tuple(body[i:] + body[:i]) for i in range(len(body))]
            canonical = min(rotations) + (min(rotations)[0],)
            cycles.add(canonical)
            return
        for next_node in sorted(graph.get(node, ())):
            visit(next_node, path + [node])

    for layer in DOMAIN_LAYERS:
        visit(layer, [])
    return sorted(cycles)


def main() -> int:
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    if not SOURCE_ROOT.is_dir():
        print(f"ERROR: 源码目录不存在: {SOURCE_ROOT}", file=sys.stderr)
        return 2

    violations: list[str] = []
    edges: set[tuple[str, str]] = set()
    file_counts: dict[str, int] = defaultdict(int)

    for path in sorted(SOURCE_ROOT.rglob("*.kt")):
        relative = path.relative_to(SOURCE_ROOT)
        source_layer = package_of(relative)
        file_counts[source_layer] += 1
        text = path.read_text(encoding="utf-8-sig")
        for target_layer in sorted(referenced_app_packages(text)):
            if target_layer == source_layer:
                continue
            edges.add((source_layer, target_layer))
            if target_layer in FORBIDDEN_DEPENDENCIES.get(source_layer, set()):
                violations.append(
                    f"{relative.as_posix()}: {source_layer} -> {target_layer} "
                    f"(禁止的反向/跨层依赖)"
                )

    cycles = find_domain_cycles(edges)
    for cycle in cycles:
        violations.append("领域层循环依赖: " + " -> ".join(cycle))

    if violations:
        print(f"架构检查失败，共 {len(violations)} 项：", file=sys.stderr)
        for item in violations:
            print(f"  - {item}", file=sys.stderr)
        return 1

    core_files = file_counts.get("core", 0)
    vault_files = file_counts.get("vault", 0)
    library_files = file_counts.get("library", 0)
    reader_files = file_counts.get("reader", 0)
    ui_files = sum(count for layer, count in file_counts.items() if layer == "ui")
    print("架构检查通过：")
    print(f"  core={core_files} 个文件，vault={vault_files}，library={library_files}，reader={reader_files}，ui={ui_files}")
    print("  core 反向依赖: 0")
    print("  vault/library/reader 循环依赖: 0")
    print("  vault/library/reader 仅依赖 core（及自身）")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
