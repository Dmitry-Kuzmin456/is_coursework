#!/usr/bin/env bash
# Requires XeLaTeX, Python with CairoSVG, and the exported SVG diagrams.
set -euo pipefail

report_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
stage3_build_dir="$(mktemp -d)"
trap 'rm -rf "$stage3_build_dir"' EXIT

if command -v brew >/dev/null 2>&1; then
    export DYLD_FALLBACK_LIBRARY_PATH="$(brew --prefix)/lib${DYLD_FALLBACK_LIBRARY_PATH:+:$DYLD_FALLBACK_LIBRARY_PATH}"
fi

python3 - "$report_dir" "$stage3_build_dir" <<'PY'
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

import cairosvg

report = Path(sys.argv[1])
output = Path(sys.argv[2])
source = (report / "report.tex").read_text(encoding="utf-8")
blocks = re.findall(r"^\\diagram\{[0-9.]+\}\{[^}]+\}\{([^}]+)\}", source, re.M)

svg_namespace = "http://www.w3.org/2000/svg"
ET.register_namespace("", svg_namespace)
for block in blocks:
    svg = ET.parse(report.parent / "uml_stage3" / f"{block}.svg").getroot()
    for parent in svg.iter():
        for node in list(parent):
            if node.tag == f"{{{svg_namespace}}}text" and (node.text or "").startswith("РемКомСтрой — "):
                parent.remove(node)
    cairosvg.svg2pdf(bytestring=ET.tostring(svg), write_to=str(output / f"{block}.pdf"))
PY

cp "$report_dir/report.tex" "$stage3_build_dir/"
cd "$stage3_build_dir"
for pass in 1 2; do
    if ! xelatex -interaction=nonstopmode -halt-on-error report.tex > xelatex.log; then
        cat xelatex.log >&2
        exit 1
    fi
done
cp report.pdf "$report_dir/"
