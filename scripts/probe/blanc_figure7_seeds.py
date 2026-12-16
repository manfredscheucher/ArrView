"""Wiring diagrams of the seeds in Figure 7 of Blanc, "The best polynomial bounds for the number of
triangles in a simple arrangement of n pseudo-lines" (https://arxiv.org/abs/0801.2845), read from
the vector drawing in the paper's PDF (page 10). Provenance of `BlancFamily`'s seeds (Families.kt).

Usage: python blanc_figure7_seeds.py <paper.pdf>   (needs pypdfium2 and numpy)

Each pseudoline of the figure is either a stroked path (its centre line) or a filled outline of a
thick curve; for an outline the centre line is the midpoint of every boundary point and the nearest
boundary point across. Every two centre lines must cross exactly once, and the ends around the
figure must come in the order a_1..a_m, b_1..b_m (a_i, b_i the ends of one pseudoline), so the
figure plus a line far away is a projective arrangement. Prints for every figure the swaps of its
wiring diagram (tracks, 0 on top), the input of `WiringDiagram(m, swaps)`.
"""
import ctypes
import math
import sys

import numpy as np
import pypdfium2 as pdfium
import pypdfium2.raw as raw

LINETO, BEZIERTO, MOVETO = 0, 1, 2


def page_paths(pdf, page_no):
    doc = pdfium.PdfDocument(pdf)
    page = doc[page_no - 1]
    out = []

    def matrix(o):
        m = raw.FS_MATRIX()
        raw.FPDFPageObj_GetMatrix(o, m)
        return (m.a, m.b, m.c, m.d, m.e, m.f)

    def compose(m, n):
        a, b, c, d, e, f = m
        A, B, C, D, E, F = n
        return (a * A + b * C, a * B + b * D, c * A + d * C, c * B + d * D, e * A + f * C + E, e * B + f * D + F)

    def walk(objs, outer):
        for o in objs:
            t = raw.FPDFPageObj_GetType(o)
            m = compose(matrix(o), outer)
            if t == raw.FPDF_PAGEOBJ_FORM:
                walk([raw.FPDFFormObj_GetObject(o, i) for i in range(raw.FPDFFormObj_CountObjects(o))], m)
            elif t == raw.FPDF_PAGEOBJ_PATH:
                segs = []
                for i in range(raw.FPDFPath_CountSegments(o)):
                    s = raw.FPDFPath_GetPathSegment(o, i)
                    x, y = ctypes.c_float(), ctypes.c_float()
                    raw.FPDFPathSegment_GetPoint(s, x, y)
                    X = x.value * m[0] + y.value * m[2] + m[4]
                    Y = x.value * m[1] + y.value * m[3] + m[5]
                    segs.append((raw.FPDFPathSegment_GetType(s), X, Y))
                fill, stroke = ctypes.c_int(), ctypes.c_int()
                raw.FPDFPath_GetDrawMode(o, fill, stroke)
                out.append((segs, fill.value != 0))

    walk([raw.FPDFPage_GetObject(page, i) for i in range(raw.FPDFPage_CountObjects(page))], (1, 0, 0, 1, 0, 0))
    return out


def flatten(segs, steps=24):
    pts = []
    i = 0
    while i < len(segs):
        t, x, y = segs[i]
        if t in (MOVETO, LINETO):
            pts.append((x, y))
            i += 1
        else:
            p0 = pts[-1]
            c1, c2, p3 = segs[i][1:], segs[i + 1][1:], segs[i + 2][1:]
            for k in range(1, steps + 1):
                u = k / steps
                w = ((1 - u) ** 3, 3 * (1 - u) ** 2 * u, 3 * (1 - u) * u * u, u ** 3)
                pts.append(tuple(w[0] * p0[j] + w[1] * c1[j] + w[2] * c2[j] + w[3] * p3[j] for j in range(2)))
            i += 3
    return np.array(pts)


def resample(pts, step, closed):
    if closed:
        pts = np.vstack([pts, pts[:1]])
    seg = np.linalg.norm(np.diff(pts, axis=0), axis=1)
    s = np.concatenate([[0], np.cumsum(seg)])
    t = np.arange(0, s[-1], step)
    return np.column_stack([np.interp(t, s, pts[:, 0]), np.interp(t, s, pts[:, 1])])


def centre_line(outline):
    """The centre line of a filled thick curve: the boundary is cap, side, cap, side."""
    p = resample(outline, 0.05, closed=True)
    n = len(p)
    idx = np.arange(n)
    d2 = ((p[:, None, :] - p[None, :, :]) ** 2).sum(axis=2)
    cyc = np.abs(idx[:, None] - idx[None, :])
    cyc = np.minimum(cyc, n - cyc)
    d2[cyc < 80] = np.inf  # 4 pt of boundary around a point are its own side
    o = d2.argmin(axis=1)
    d = (o - idx) % n
    jumps = np.diff(np.concatenate([d, d[:1]]))  # d jumps from about 0 to about n at the two caps
    caps = sorted(np.argsort(-np.abs(jumps))[:2])
    a, b = caps
    side = idx[a + 1:b + 1] if b - a > n // 4 else np.concatenate([idx[b + 1:], idx[:a + 1]])
    mid = (p[side] + p[o[side]]) / 2
    return mid[::4]


def crossings(lines):
    """Pairwise crossings: for every line the list of (parameter, other line); each pair exactly once."""
    m = len(lines)
    seq = [[] for _ in range(m)]
    for i in range(m):
        A, B = lines[i][:-1], lines[i][1:]
        for j in range(i + 1, m):
            C, D = lines[j][:-1], lines[j][1:]
            r = B - A
            s = D - C
            den = r[:, None, 0] * s[None, :, 1] - r[:, None, 1] * s[None, :, 0]
            q = C[None, :, :] - A[:, None, :]
            with np.errstate(divide="ignore", invalid="ignore"):
                t = (q[..., 0] * s[None, :, 1] - q[..., 1] * s[None, :, 0]) / den
                u = (q[..., 0] * r[:, None, 1] - q[..., 1] * r[:, None, 0]) / den
            hit = np.argwhere((t >= 0) & (t < 1) & (u >= 0) & (u < 1))
            if len(hit) != 1:
                raise SystemExit(f"lines {i} and {j} cross {len(hit)} times")
            k, l = hit[0]
            seq[i].append((k + t[k, l], j))
            seq[j].append((l + u[k, l], i))
    return [[j for _, j in sorted(s)] for s in seq]


def wiring(lines):
    m = len(lines)
    centre = np.mean(np.vstack(lines), axis=0)
    ends = []
    for i, line in enumerate(lines):
        for e, pt in ((0, line[0]), (1, line[-1])):
            ends.append((math.atan2(pt[1] - centre[1], pt[0] - centre[0]), i, e))
    ends.sort()
    labels = [i for _, i, _ in ends]
    start = None
    for r in range(2 * m):
        rot = labels[r:] + labels[:r]
        if rot[:m] == rot[m:]:
            start = r
            break
    if start is None:
        raise SystemExit("the ends are not in the order a_1..a_m, b_1..b_m")
    first = (ends[start:] + ends[:start])[:m]
    seq = crossings(lines)
    # orient every line from its end among the first m (counter-clockwise: the left side, top to bottom)
    order = []
    local = []
    for _, i, e in first:
        order.append(i)
    for i in range(m):
        e = next(e for _, k, e in first if k == i)
        local.append(seq[i] if e == 0 else seq[i][::-1])
    wire = {line: w for w, line in enumerate(order)}
    local = [[wire[j] for j in local[order[w]]] for w in range(m)]
    on = list(range(m))
    pos = [0] * m
    swaps = []
    while len(swaps) < m * (m - 1) // 2:
        for t in range(m - 1):
            a, b = on[t], on[t + 1]
            if pos[a] < len(local[a]) and pos[b] < len(local[b]) and local[a][pos[a]] == b and local[b][pos[b]] == a:
                swaps.append(t)
                pos[a] += 1
                pos[b] += 1
                on[t], on[t + 1] = b, a
                break
        else:
            raise SystemExit("the sweep is stuck: the local sequences are not of a pseudoline arrangement")
    return swaps


def main():
    paths = page_paths(sys.argv[1], 10)
    boxes = {  # the panels of Figure 7 (PDF points), from the page's layout
        3: (140, 175, 570, 680), 15: (250, 365, 565, 680), 21: (140, 250, 445, 560),
        23: (250, 365, 445, 560), 27: (362, 475, 445, 560),
    }
    for m, (x0, x1, y0, y1) in boxes.items():
        lines = []
        for segs, filled in paths:
            xs = [s[1] for s in segs]
            ys = [s[2] for s in segs]
            if not (x0 <= min(xs) and max(xs) <= x1 and y0 <= min(ys) and max(ys) <= y1) or len(segs) < 2:
                continue
            pts = flatten(segs)
            lines.append(centre_line(pts) if filled else resample(pts, 0.2, closed=False))
        if len(lines) != m:
            raise SystemExit(f"figure {m}: {len(lines)} curves")
        swaps = wiring(lines)
        print(m, ",".join(map(str, swaps)))


if __name__ == "__main__":
    main()
