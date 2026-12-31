"""앱이 쓰는 셰이더를 PC 그래픽카드로 그려 한 장에 늘어놓는다.
쓰는 법: python tools/sea/preview.py 나올파일.png [칸너비x칸높이] kind:moon,water:night,t:3.6 ..."""
import json, math, pathlib, subprocess, sys, tempfile
ROOT = pathlib.Path(__file__).resolve().parents[2]
A = ROOT / 'app/src/main/assets/sea'
CHROME = r'C:\Program Files\Google\Chrome\Application\chrome.exe'


def main():
    out = pathlib.Path(sys.argv[1]).resolve(); args = sys.argv[2:]
    w, h = 405, 900
    if args and 'x' in args[0] and ':' not in args[0]: w, h = map(int, args.pop(0).split('x'))
    shots = []
    for s in args:
        d = dict(kv.split(':') for kv in s.split(',')); shots.append({k: (v if k in ('kind', 'water') else float(v)) for k, v in d.items()})
    cols = min(len(shots), 5); rows = math.ceil(len(shots) / cols)
    src = {p.name: p.read_text(encoding='utf8') for p in A.iterdir() if p.suffix in ('.glsl', '.vert', '.frag')}
    j = lambda n: (A / n).read_text(encoding='utf8')
    html = f'<style>*{{margin:0}}body{{background:#000;width:{cols*w}px;font-size:0}}pre{{color:#f66;font:14px monospace;white-space:pre-wrap}}</style><body><script>const SRC={json.dumps(src)},SPECIES={j("species.json")},WATERS={j("waters.json")},SHOTS={json.dumps(shots)},W={w},H={h};{(ROOT / "tools/sea/preview.js").read_text(encoding="utf8")}</script>'
    with tempfile.TemporaryDirectory() as t:
        p = pathlib.Path(t) / 'p.html'; p.write_text(html, encoding='utf8')
        r = subprocess.run([CHROME, '--headless=new', '--use-angle=d3d11', '--ignore-gpu-blocklist', '--force-high-performance-gpu', '--hide-scrollbars', '--no-first-run', f'--user-data-dir={t}/u', f'--window-size={cols*w},{rows*h}', '--virtual-time-budget=20000', '--timeout=45000', f'--screenshot={out}', p.as_uri()], capture_output=True, text=True, timeout=100)
        if not out.exists(): print(r.stderr[-2000:]); sys.exit(1)


main()
