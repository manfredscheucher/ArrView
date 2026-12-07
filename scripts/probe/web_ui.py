"""Probe driver for the web build in headless Chrome (UI harmonization check, 2026-12-07).

Usage: python3 web_ui.py <debug-port> <out-dir> '<steps json>'
Steps: {"vp": [w, h, mobile]} viewport, {"guard": true} stubs window.open and blocks mailto:,
{"click": [x, y]}, {"rclick": [x, y]}, {"tap": [x, y]}, {"touchhold": [x, y, ms]}, {"text": "..."},
{"key": "Backspace"}, {"wait": s}, {"shot": "name"}, {"eval": "js"}, {"wheel": [x, y, dy]}.
"""
import json, os, sys

src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "web_cdp.py")).read().rsplit("\nmain()", 1)[0]
ns = {"__name__": "web_cdp"}
exec(compile(src, "web_cdp.py", "exec"), ns)
Cdp, base64 = ns["Cdp"], ns["base64"]

GUARD = """(() => { window.__opened = []; window.open = (u) => { window.__opened.push(String(u)); return null; };
document.addEventListener('click', e => { const a = e.target.closest && e.target.closest('a');
 if (a && String(a.href).startsWith('mailto:')) { e.preventDefault(); window.__opened.push(a.href); } }, true);
 return 'guarded'; })()"""


def touch(c, kind, pts):
    c.call("Input.dispatchTouchEvent", type=kind, touchPoints=[{"x": x, "y": y} for x, y in pts])


def main():
    port, out, steps = sys.argv[1], sys.argv[2], json.loads(sys.argv[3])
    c = Cdp(port)
    c.call("Runtime.enable")
    c.call("Page.enable")
    # every run: no window.open, no mailto (emails are forbidden)
    c.call("Runtime.evaluate", expression=GUARD, returnByValue=True)
    for st in steps:
        if "vp" in st:
            w, h, mobile = st["vp"]
            c.call("Emulation.setDeviceMetricsOverride", width=w, height=h, deviceScaleFactor=1, mobile=bool(mobile))
            c.call("Emulation.setTouchEmulationEnabled", enabled=bool(mobile), maxTouchPoints=5 if mobile else 1)
            c.pump(1.5)
        elif "wait" in st:
            c.pump(st["wait"])
        elif "shot" in st:
            r = c.call("Page.captureScreenshot", format="png")
            open(os.path.join(out, st["shot"] + ".png"), "wb").write(base64.b64decode(r["data"]))
        elif "click" in st or "rclick" in st:
            x, y = st.get("click") or st["rclick"]
            btn = "right" if "rclick" in st else "left"
            c.call("Input.dispatchMouseEvent", type="mouseMoved", x=x, y=y)
            c.call("Input.dispatchMouseEvent", type="mousePressed", x=x, y=y, button=btn, buttons=2 if btn == "right" else 1, clickCount=1)
            c.call("Input.dispatchMouseEvent", type="mouseReleased", x=x, y=y, button=btn, buttons=0, clickCount=1)
            c.pump(0.5)
        elif "tap" in st:
            x, y = st["tap"]
            touch(c, "touchStart", [(x, y)])
            c.pump(0.05)
            touch(c, "touchEnd", [])
            c.pump(0.6)
        elif "touchhold" in st:
            x, y, ms = st["touchhold"]
            touch(c, "touchStart", [(x, y)])
            c.pump(ms / 1000)
            touch(c, "touchEnd", [])
            c.pump(0.5)
        elif "wheel" in st:
            x, y, dy = st["wheel"]
            c.call("Input.dispatchMouseEvent", type="mouseWheel", x=x, y=y, deltaX=0, deltaY=dy)
            c.pump(0.5)
        elif "text" in st:
            c.call("Input.insertText", text=st["text"])
            c.pump(0.4)
        elif "key" in st:
            k = st["key"]
            vk = {"Escape": 27, "Backspace": 8, "Enter": 13}.get(k, 0)
            for t in ("rawKeyDown", "keyUp"):
                c.call("Input.dispatchKeyEvent", type=t, key=k, code=k, windowsVirtualKeyCode=vk)
            c.pump(0.4)
        elif "eval" in st:
            r = c.call("Runtime.evaluate", expression=st["eval"], returnByValue=True, awaitPromise=True)
            print("eval ->", json.dumps(r.get("result", r).get("value", r))[:300])
    r = c.call("Runtime.evaluate", expression="JSON.stringify(window.__opened || [])", returnByValue=True)
    print("opened:", r.get("result", {}).get("value"))
    print("\n".join(c.log) if c.log else "(no console output)")


main()
