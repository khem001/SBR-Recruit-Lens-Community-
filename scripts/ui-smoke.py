#!/usr/bin/env python3
"""Offline Android UI smoke checks on synthetic/empty library only.
Screenshots are evidence for manual review, not a pixel-perfect overlap detector.
"""
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "sbr.recruitlens.devicetest"
OUT = pathlib.Path("ui-verification")
OUT.mkdir(exist_ok=True)
NAV = {"ภาพรวม": "ภาพรวม", "ผู้สมัคร": "ผู้สมัคร", "ตำแหน่งงาน": "ตำแหน่งงาน", "รายงาน": "รายงานและหลักฐาน", "ตั้งค่า": "ตั้งค่า"}

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=45)

def shell(*args):
    return adb("shell", *args)

def diagnostics(key):
    for name, args in [
        ("activity", ("shell","dumpsys","activity","activities")),
        ("window", ("shell","dumpsys","window","windows")),
        ("crash", ("logcat","-d","-b","crash")),
        ("logcat", ("logcat","-d","-t","500")),
        ("screen", ("exec-out","screencap","-p")),
    ]:
        try:
            data=adb(*args)
            (OUT/(key+"-"+name+(".png" if name=="screen" else ".txt"))).write_bytes(data)
            if name=="crash":
                print(data.decode(errors="replace")[-6000:],flush=True)
        except subprocess.SubprocessError as exc:
            print("Diagnostic unavailable",name,exc,flush=True)

def tree():
    last="no response"
    for _ in range(12):
        try:
            shell("rm","-f","/data/local/tmp/sbr-ui.xml")
            dump=shell("uiautomator","dump","/data/local/tmp/sbr-ui.xml")
            last=dump.decode(errors="replace").strip()
            raw=shell("cat","/data/local/tmp/sbr-ui.xml")
            root=ET.fromstring(raw)
            packages={n.get("package") for n in root.iter("node")}
            if PKG in packages:
                return root
            last="foreground packages: "+str(sorted(p for p in packages if p))
            (OUT/"last-window.xml").write_bytes(raw)
        except (ET.ParseError,subprocess.SubprocessError) as exc:
            last=str(exc)
        print("Waiting for app hierarchy:",last,flush=True)
        time.sleep(2)
    diagnostics("hierarchy-failure")
    raise AssertionError("Unable to inspect Android view hierarchy: "+last)

def bounds(node):
    return tuple(map(int, re.findall(r"\d+", node.attrib["bounds"])))

def find(root, text, cls=None):
    return [n for n in root.iter("node") if n.get("text") == text and (cls is None or n.get("class") == cls)]

def wait_for(text, cls=None):
    for _ in range(12):
        root = tree()
        if find(root, text, cls):
            return root
        time.sleep(1)
    raise AssertionError("Missing UI text: " + text)

def tap(n):
    l,t,r,b = bounds(n)
    assert r>l and b>t, "Empty clickable region"
    shell("input","tap",str((l+r)//2),str((t+b)//2))

def verify_navigation(root):
    buttons = [n for n in root.iter("node") if n.get("class") == "android.widget.Button" and n.get("text") in NAV]
    assert buttons, "No navigation buttons visible"
    for i, a in enumerate(buttons):
        l,t,r,b = bounds(a)
        assert r>l and b>t
        for c in buttons[i+1:]:
            x,y,z,w = bounds(c)
            assert min(r,z)<=max(l,x) or min(b,w)<=max(t,y), "Overlapping navigation bounds"

def navigate(name):
    for _ in range(8):
        root = tree()
        verify_navigation(root)
        buttons = find(root,name,"android.widget.Button")
        if buttons:
            tap(buttons[0])
            return wait_for(NAV[name],"android.widget.TextView")
        hosts = [n for n in root.iter("node") if n.get("class")=="android.widget.HorizontalScrollView"]
        assert hosts, "Missing navigation scroll container"
        l,t,r,b = bounds(hosts[0])
        shell("input","swipe",str(r-16),str((t+b)//2),str(l+16),str((t+b)//2),"350")
    raise AssertionError("Cannot reach navigation: " + name)

def reveal_button(text):
    for _ in range(10):
        root=tree()
        buttons=find(root,text,"android.widget.Button")
        if buttons and buttons[0].get("enabled")=="true":
            return buttons[0]
        if buttons:
            time.sleep(1)
            continue
        hosts=[n for n in root.iter("node") if n.get("class")=="android.widget.ScrollView"]
        assert hosts, "Missing workspace scroll container"
        l,t,r,b=bounds(hosts[0])
        shell("input","swipe",str((l+r)//2),str(b-25),str((l+r)//2),str(t+25),"350")
    raise AssertionError("Cannot reach button: "+text)

def capture(key, root):
    (OUT / (key+".xml")).write_bytes(ET.tostring(root, encoding="utf-8"))
    png=adb("exec-out","screencap","-p")
    assert png.startswith(b"\x89PNG"), "Screenshot invalid"
    (OUT / (key+".png")).write_bytes(png)

def run_case(key, size, font):
    shell("am","force-stop",PKG)
    shell("wm","size",size)
    shell("wm","density","160")
    shell("settings","put","system","font_scale",font)
    shell("input","keyevent","KEYCODE_WAKEUP")
    shell("wm","dismiss-keyguard")
    shell("cmd","statusbar","collapse")
    time.sleep(3)
    started=shell("am","start","-W","-n",PKG+"/.MainActivity").decode(errors="replace")
    print(key,started,flush=True)
    if "Error:" in started or "Exception" in started:
        raise AssertionError(started)
    time.sleep(4)
    # Startup only: dismiss keyguard and relaunch if a system window intercepted launch.
    for attempt in range(3):
        focused=shell("dumpsys","activity","activities").decode(errors="replace")
        if any(PKG in line for line in focused.splitlines() if "mResumedActivity" in line or "topResumedActivity" in line):
            break
        shell("input","keyevent","KEYCODE_WAKEUP")
        shell("wm","dismiss-keyguard")
        shell("cmd","statusbar","collapse")
        shell("am","start","-W","-n",PKG+"/.MainActivity")
        time.sleep(4)
    wait_for("ภาพรวม","android.widget.TextView")
    for idx,name in enumerate(NAV):
        root=navigate(name)
        verify_navigation(root)
        if name=="ภาพรวม":
            for duplicate in ("นำเข้าเอกสาร","เริ่มวิเคราะห์ทั้งหมด","วิเคราะห์ทั้งหมด","ดูรายงาน","ดูเอกสารทั้งหมด"):
                assert not find(root,duplicate,"android.widget.Button"), "Duplicate dashboard action: "+duplicate
        if name=="ผู้สมัคร":
            for action in ("นำเข้าเอกสาร","วิเคราะห์ทั้งหมด"):
                reveal_button(action)
            root=tree()
        capture(key+"-"+str(idx),root)
    # Connect is a settings subpage, including in the offline build.
    root=navigate("ตั้งค่า")
    tap(reveal_button("เปิดหน้า Connect"))
    root=wait_for("Connect","android.widget.TextView")
    capture(key+"-connect",root)
    shell("input","keyevent","4")
    wait_for("ตั้งค่า","android.widget.TextView")
    tap(reveal_button("จัดการโมเดล AI"))
    root=wait_for("โมเดล AI","android.widget.TextView")
    for label in ("OCR","Vision","Text AI"):
        wait_for(label,"android.widget.TextView")
    capture(key+"-models",tree())
    if key=="tablet-landscape":
        # Use the empty offline build: disable image AI, save, restart and verify the saved selection.
        root=wait_for("ภาพอัตโนมัติ")
        tap(find(root,"ภาพอัตโนมัติ")[0])
        root=wait_for("ไม่ใช้ AI ภาพ")
        tap(find(root,"ไม่ใช้ AI ภาพ")[0])
        tap(reveal_button("บันทึก"))
        wait_for("บันทึกโมเดลแล้ว","android.widget.TextView")
        shell("am","force-stop",PKG)
        shell("am","start","-W","-n",PKG+"/.MainActivity")
        wait_for("ภาพรวม","android.widget.TextView")
        navigate("ตั้งค่า")
        tap(reveal_button("จัดการโมเดล AI"))
        wait_for("ไม่ใช้ AI ภาพ")
        capture(key+"-models-restored",tree())
        tap(find(tree(),"ไม่ใช้ AI ภาพ")[0])
        tap(find(wait_for("ภาพอัตโนมัติ"),"ภาพอัตโนมัติ")[0])
        tap(reveal_button("บันทึก"))
    shell("input","keyevent","4")
    wait_for("ตั้งค่า","android.widget.TextView")
    print("PASS", key, flush=True)

try:
    shell("settings","put","system","accelerometer_rotation","0")
    shell("settings","put","system","user_rotation","0")
    for case in [("phone","360x800","1.0"),("tablet-portrait","800x1280","1.0"),("tablet-landscape","1280x800","1.0"),("large-text","360x800","1.3")]:
        try:
            run_case(*case)
        except Exception:
            diagnostics(case[0])
            raise
finally:
    shell("am","force-stop",PKG)
    shell("wm","size","reset")
    shell("wm","density","reset")
    shell("settings","put","system","font_scale","1.0")
