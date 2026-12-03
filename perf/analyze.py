"""
Turns the raw results of a test run into tables and charts for the performance report.
Only the Python standard library is used. The jfr tool of the JDK must be on the PATH for the "jfr" step.

  python perf/analyze.py stats  <results.jtl>              <out/stats.json>
  python perf/analyze.py jfr    <recording.jfr> <results.jtl> <out/jfr.json>
  python perf/analyze.py charts <run-folder> [<run-folder> ...]      (each folder holds stats.json and jfr.json)
  python perf/analyze.py merge  <out-folder> <run-folder> [<run-folder> ...]   (average of several runs -> stats.json)
  python perf/analyze.py bars   <folder>                                         (charts of one run or of a merge)
  python perf/analyze.py compare <before-folder> <after-folder> <out-folder>
"""
import csv
import json
import math
import os
import subprocess
import sys
from datetime import datetime


# ---------------------------------------------------------------- JMeter results (.jtl)

def percentile(sorted_values, p):
    if not sorted_values:
        return 0
    index = max(0, math.ceil(p / 100 * len(sorted_values)) - 1)
    return sorted_values[index]


def read_jtl(path):
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def stats(jtl_path, out_path):
    """One line per request name: count, errors, average, median, p90, p95, p99, max, throughput."""
    by_label = {}
    for row in read_jtl(jtl_path):
        by_label.setdefault(row["label"], []).append(row)
    result = {}
    for label, rows in sorted(by_label.items()):
        times = sorted(int(r["elapsed"]) for r in rows)
        start = min(int(r["timeStamp"]) for r in rows)
        end = max(int(r["timeStamp"]) + int(r["elapsed"]) for r in rows)
        errors = sum(1 for r in rows if r["success"] != "true")
        seconds = max((end - start) / 1000, 0.001)
        result[label] = {
            "samples": len(rows),
            "errors": errors,
            "avg_ms": round(sum(times) / len(times), 1),
            "median_ms": percentile(times, 50),
            "p90_ms": percentile(times, 90),
            "p95_ms": percentile(times, 95),
            "p99_ms": percentile(times, 99),
            "max_ms": times[-1],
            "throughput_rps": round(len(rows) / seconds, 1),
            "start": start,
            "end": end,
        }
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, indent=1)
    print_table(result)


def print_table(result):
    print("| Request | Samples | Errors | Avg ms | Median | p95 | p99 | Max | Req/s |")
    print("|---|---:|---:|---:|---:|---:|---:|---:|---:|")
    for label, s in result.items():
        if label.startswith("00"):
            continue
        print("| %s | %d | %d | %s | %s | %s | %s | %s | %s |" % (
            label, s["samples"], s["errors"], s["avg_ms"], s["median_ms"], s["p95_ms"], s["p99_ms"],
            s["max_ms"], s["throughput_rps"]))


# ---------------------------------------------------------------- Java Flight Recorder (.jfr)

def epoch_ms(iso):
    iso = iso.replace("Z", "+00:00")
    return datetime.fromisoformat(iso).timestamp() * 1000


def jfr_print(recording, events, depth=None):
    cmd = ["jfr", "print", "--json", "--events", events]
    if depth:
        cmd += ["--stack-depth", str(depth)]
    cmd.append(recording)
    out = subprocess.run(cmd, capture_output=True, text=True, check=True, encoding="utf-8").stdout
    return json.loads(out)["recording"]["events"]


def jfr(recording, jtl_path, out_path):
    """CPU load, heap after each GC, thread count, GC pauses and the busiest application methods."""
    run = {}
    cpu = [{"t": epoch_ms(e["values"]["startTime"]),
            "jvm": round((e["values"]["jvmUser"] + e["values"]["jvmSystem"]) * 100, 1),
            "machine": round(e["values"]["machineTotal"] * 100, 1)}
           for e in jfr_print(recording, "jdk.CPULoad")]
    heap = [{"t": epoch_ms(e["values"]["startTime"]), "used_mb": round(e["values"]["heapUsed"] / 1048576, 1)}
            for e in jfr_print(recording, "jdk.GCHeapSummary") if e["values"]["when"] == "After GC"]
    threads = [{"t": epoch_ms(e["values"]["startTime"]), "active": e["values"]["activeCount"],
                "peak": e["values"]["peakCount"]} for e in jfr_print(recording, "jdk.JavaThreadStatistics")]
    pauses = [e["values"]["duration"] for e in jfr_print(recording, "jdk.GarbageCollection")]

    samples = jfr_print(recording, "jdk.ExecutionSample", depth=64)
    own, top = {}, {}
    for e in samples:
        frames = e["values"]["stackTrace"]["frames"]
        if not frames:
            continue
        m = frames[0]["method"]
        name = m["type"]["name"].replace("/", ".") + "." + m["name"]
        top[name] = top.get(name, 0) + 1
        for f in frames:
            t = f["method"]["type"]["name"].replace("/", ".")
            if t.startswith("com.example."):
                name = t.split(".")[-1] + "." + f["method"]["name"]
                own[name] = own.get(name, 0) + 1
                break
    total = max(len(samples), 1)

    def best(counter, n=8):
        return [{"method": k, "samples": v, "percent": round(v * 100 / total, 1)}
                for k, v in sorted(counter.items(), key=lambda kv: -kv[1])[:n]]

    run["cpu"], run["heap"], run["threads"] = cpu, heap, threads
    run["gc_pauses"] = pauses
    run["execution_samples"] = len(samples)
    run["hot_methods"] = best(top)
    run["hot_app_methods"] = best(own)
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(run, f)
    print_jfr(run)


def to_ms(text):
    # jfr prints durations like "PT0.012S"
    return float(text[2:-1]) * 1000 if text.startswith("PT") and text.endswith("S") else 0.0


def print_jfr(run):
    cpu = run["cpu"]
    jvm = [c["jvm"] for c in cpu]
    heap = [h["used_mb"] for h in run["heap"]]
    threads = [t["active"] for t in run["threads"]]
    pauses = [to_ms(p) for p in run["gc_pauses"]]
    print("CPU of the JVM: average %.1f %%, peak %.1f %%" % (sum(jvm) / max(len(jvm), 1), max(jvm or [0])))
    print("Heap after GC: min %.0f MB, max %.0f MB" % (min(heap or [0]), max(heap or [0])))
    print("Live threads: min %d, max %d" % (min(threads or [0]), max(threads or [0])))
    print("GC: %d collections, total pause %.0f ms, longest %.0f ms" % (len(pauses), sum(pauses), max(pauses or [0])))
    print("Busiest methods (top frame):")
    for h in run["hot_methods"]:
        print("  %5.1f %%  %s" % (h["percent"], h["method"]))
    print("Busiest application methods (first com.example frame on the stack):")
    for h in run["hot_app_methods"]:
        print("  %5.1f %%  %s" % (h["percent"], h["method"]))


# ---------------------------------------------------------------- SVG charts

COLORS = ["#2563eb", "#dc2626", "#16a34a", "#d97706", "#7c3aed", "#0891b2"]
FONT = "font-family='Segoe UI, Arial, sans-serif'"


def svg_wrap(w, h, body, title):
    return ("<svg xmlns='http://www.w3.org/2000/svg' width='%d' height='%d' viewBox='0 0 %d %d'>"
            "<rect width='100%%' height='100%%' fill='white'/>"
            "<text x='%d' y='24' %s font-size='15' font-weight='bold' text-anchor='middle' fill='#111'>%s</text>%s</svg>"
            % (w, h, w, h, w // 2, FONT, title, body))


def bar_chart(path, title, labels, series, unit, log=False):
    """Grouped horizontal bars. series = [(name, [values])]. Logarithmic scale when values differ a lot."""
    w, left, row_h = 900, 230, 22 * len(series) + 14
    h = 70 + row_h * len(labels) + 30
    top_v = max(max(v) for _, v in series) or 1

    def length(v):
        if v <= 0:
            return 0
        if log:
            return (math.log10(v + 1) / math.log10(top_v + 1)) * (w - left - 110)
        return v / top_v * (w - left - 110)

    body = ""
    for i, label in enumerate(labels):
        y = 50 + i * row_h
        body += "<text x='%d' y='%d' %s font-size='12' text-anchor='end' fill='#222'>%s</text>" % (
            left - 8, y + row_h / 2, FONT, label)
        for j, (name, values) in enumerate(series):
            bw = length(values[i])
            by = y + j * 22
            body += "<rect x='%d' y='%d' width='%.1f' height='18' fill='%s'/>" % (left, by, bw, COLORS[j])
            body += "<text x='%.1f' y='%d' %s font-size='11' fill='#222'>%s %s</text>" % (
                left + bw + 5, by + 13, FONT, fmt(values[i]), unit)
    lx = left
    for j, (name, _) in enumerate(series):
        body += "<rect x='%d' y='%d' width='12' height='12' fill='%s'/><text x='%d' y='%d' %s font-size='12'>%s</text>" % (
            lx, h - 22, COLORS[j], lx + 17, h - 12, FONT, name)
        lx += 150
    if log:
        body += "<text x='%d' y='42' %s font-size='11' fill='#666' text-anchor='end'>logarithmic scale</text>" % (w - 10, FONT)
    with open(path, "w", encoding="utf-8") as f:
        f.write(svg_wrap(w, h, body, title))


def fmt(v):
    return ("%.0f" % v) if v >= 100 else ("%.1f" % v).rstrip("0").rstrip(".")


def line_chart(path, title, series, unit, bands, t0, t1, y_max=None):
    """series = [(name, [(t_ms, value)])]. bands = [(label, start_ms, end_ms)] shaded in the background."""
    w, h, l, r, t, b = 900, 300, 55, 15, 40, 50
    y_max = y_max or max((v for _, pts in series for _, v in pts), default=1) * 1.1 or 1
    span = max(t1 - t0, 1)

    def x(ms):
        return l + (ms - t0) / span * (w - l - r)

    def y(v):
        return h - b - v / y_max * (h - t - b)

    body = ""
    for i, (label, s, e) in enumerate(bands):
        body += "<rect x='%.1f' y='%d' width='%.1f' height='%d' fill='%s' opacity='0.10'/>" % (
            x(s), t, max(x(e) - x(s), 1), h - t - b, "#2563eb" if i % 2 == 0 else "#888")
        body += "<text x='%.1f' y='%d' %s font-size='11' fill='#444' text-anchor='middle'>%s</text>" % (
            (x(s) + x(e)) / 2, t + 14, FONT, label[:2])
    for k in range(5):
        v = y_max * k / 4
        body += "<line x1='%d' x2='%d' y1='%.1f' y2='%.1f' stroke='#ddd'/><text x='%d' y='%.1f' %s font-size='11' text-anchor='end' fill='#444'>%s</text>" % (
            l, w - r, y(v), y(v), l - 6, y(v) + 4, FONT, fmt(v))
    for j, (name, pts) in enumerate(series):
        d = " ".join("%s%.1f,%.1f" % ("M" if i == 0 else "L", x(p[0]), y(p[1])) for i, p in enumerate(pts))
        body += "<path d='%s' fill='none' stroke='%s' stroke-width='1.6'/>" % (d, COLORS[j])
        body += "<rect x='%d' y='%d' width='12' height='12' fill='%s'/><text x='%d' y='%d' %s font-size='12'>%s</text>" % (
            l + j * 170, h - 18, COLORS[j], l + j * 170 + 17, h - 8, FONT, name)
    body += "<text x='%d' y='%d' %s font-size='11' fill='#444' transform='rotate(-90 14 %d)'>%s</text>" % (
        14, h // 2 + 20, FONT, h // 2 + 20, unit)
    with open(path, "w", encoding="utf-8") as f:
        f.write(svg_wrap(w, h, body, title))


def charts(folder):
    """Timeline charts of one run: CPU, heap and threads, with one shaded band per tested request."""
    st = json.load(open(os.path.join(folder, "stats.json"), encoding="utf-8"))
    run = json.load(open(os.path.join(folder, "jfr.json"), encoding="utf-8"))
    bands = [(k, v["start"], v["end"]) for k, v in st.items() if not k.startswith("00")]
    t0, t1 = min(b[1] for b in bands), max(b[2] for b in bands)

    def inside(points):
        return [p for p in points if t0 <= p[0] <= t1]

    name = os.path.basename(os.path.normpath(folder))
    line_chart(os.path.join(folder, "cpu.svg"), "CPU during the %s test (JMeter + app + databases share this machine)" % name,
               [("JVM (the application)", inside([(c["t"], c["jvm"]) for c in run["cpu"]])),
                ("whole machine", inside([(c["t"], c["machine"]) for c in run["cpu"]]))], "% CPU", bands, t0, t1, 100)
    line_chart(os.path.join(folder, "memory.svg"), "Heap used after each garbage collection (%s)" % name,
               [("heap used", inside([(h["t"], h["used_mb"]) for h in run["heap"]]))], "MB", bands, t0, t1)
    line_chart(os.path.join(folder, "threads.svg"), "Live JVM threads (%s)" % name,
               [("live threads", inside([(x["t"], x["active"]) for x in run["threads"]]))], "threads", bands, t0, t1)
    print("charts written to", folder)


def merge(out, folders):
    """The mean of several runs of the same test. Samples and errors are added, the times are averaged."""
    runs = [json.load(open(os.path.join(f, "stats.json"), encoding="utf-8")) for f in folders]
    result = {}
    for label in runs[0]:
        rows = [r[label] for r in runs if label in r]
        mean = lambda key: round(sum(x[key] for x in rows) / len(rows), 1)
        result[label] = {
            "samples": sum(x["samples"] for x in rows), "errors": sum(x["errors"] for x in rows),
            "avg_ms": mean("avg_ms"), "median_ms": mean("median_ms"), "p90_ms": mean("p90_ms"),
            "p95_ms": mean("p95_ms"), "p99_ms": mean("p99_ms"), "max_ms": max(x["max_ms"] for x in rows),
            "throughput_rps": mean("throughput_rps"),
            "avg_ms_runs": [x["avg_ms"] for x in rows], "throughput_runs": [x["throughput_rps"] for x in rows],
            "start": rows[0]["start"], "end": rows[0]["end"],
        }
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, "stats.json"), "w", encoding="utf-8") as f:
        json.dump(result, f, indent=1)
    print_table(result)


def bars(folder):
    st = json.load(open(os.path.join(folder, "stats.json"), encoding="utf-8"))
    labels = [k for k in st if not k.startswith("00")]
    short = [k[3:] for k in labels]
    bar_chart(os.path.join(folder, "latency.svg"), "Response time, 20 users (lower is better)", short,
              [("Average", [st[k]["avg_ms"] for k in labels]), ("95th percentile", [st[k]["p95_ms"] for k in labels])],
              "ms", log=True)
    bar_chart(os.path.join(folder, "throughput.svg"), "Throughput, 20 users (higher is better)", short,
              [("Requests per second", [st[k]["throughput_rps"] for k in labels])], "req/s", log=True)
    print("bars written to", folder)


def compare(before, after, out):
    """Before/after bar charts of the average latency and of the throughput."""
    b = json.load(open(os.path.join(before, "stats.json"), encoding="utf-8"))
    a = json.load(open(os.path.join(after, "stats.json"), encoding="utf-8"))
    labels = [k for k in b if not k.startswith("00") and k in a]
    os.makedirs(out, exist_ok=True)
    short = [k[3:] for k in labels]
    bar_chart(os.path.join(out, "latency-avg.svg"), "Average response time (lower is better)", short,
              [("Baseline", [b[k]["avg_ms"] for k in labels]), ("Optimized", [a[k]["avg_ms"] for k in labels])], "ms", log=True)
    bar_chart(os.path.join(out, "latency-p95.svg"), "95th percentile response time (lower is better)", short,
              [("Baseline", [b[k]["p95_ms"] for k in labels]), ("Optimized", [a[k]["p95_ms"] for k in labels])], "ms", log=True)
    bar_chart(os.path.join(out, "throughput.svg"), "Throughput (higher is better)", short,
              [("Baseline", [b[k]["throughput_rps"] for k in labels]), ("Optimized", [a[k]["throughput_rps"] for k in labels])],
              "req/s", log=True)
    print("| Request | Baseline avg | Optimized avg | Change | Baseline p95 | Optimized p95 | Baseline req/s | Optimized req/s |")
    print("|---|---:|---:|---:|---:|---:|---:|---:|")
    for k in labels:
        change = (1 - a[k]["avg_ms"] / b[k]["avg_ms"]) * 100 if b[k]["avg_ms"] else 0
        print("| %s | %s ms | %s ms | %+.0f %% | %s ms | %s ms | %s | %s |" % (
            k[3:], b[k]["avg_ms"], a[k]["avg_ms"], -change, b[k]["p95_ms"], a[k]["p95_ms"],
            b[k]["throughput_rps"], a[k]["throughput_rps"]))


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "stats":
        stats(sys.argv[2], sys.argv[3])
    elif cmd == "jfr":
        jfr(sys.argv[2], sys.argv[3], sys.argv[4])
    elif cmd == "charts":
        for folder in sys.argv[2:]:
            charts(folder)
    elif cmd == "merge":
        merge(sys.argv[2], sys.argv[3:])
    elif cmd == "bars":
        bars(sys.argv[2])
    elif cmd == "compare":
        compare(sys.argv[2], sys.argv[3], sys.argv[4])
    else:
        print(__doc__)
