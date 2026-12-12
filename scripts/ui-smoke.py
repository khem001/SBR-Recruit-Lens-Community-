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
NAV = {"ภาพรวม": "ภาพรวม", "เอกสาร": "เอกสาร", "ตำแหน่งงาน": "ตำแหน่งงาน", "รายงาน": "รายงานและหลักฐาน", "ตั้งค่า": "ตั้งค่า"}

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=45)

def shell(*args):
    return adb("shell", *args)

def tree():
    for _ in range(5):
        try:
            shell("rm", "-f", "/sdcard/sbr-ui.xml")
            shell("uiautomator", "dump", "/sdcard/sbr-ui.xml")
            root = ET.fromstring(shell("cat", "/sdcard/sbr-ui.xml"))
            if any(n.get("package") == PKG for n in root.iter("node")):
                return root
            time.sleep(1)
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise AssertionError("Unable to inspect Android view hierarchy")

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
    shell("input","keyevent","82")
    shell("am","start","-W","-n",PKG+"/.MainActivity")
    wait_for("ภาพรวม","android.widget.TextView")
    for idx,name in enumerate(NAV):
        root=navigate(name)
        verify_navigation(root)
        capture(key+"-"+str(idx),root)
    # Connect is a settings subpage, including in the offline build.
    root=navigate("ตั้งค่า")
    tap(reveal_button("เปิดหน้า Connect"))
    root=wait_for("Connect","android.widget.TextView")
    capture(key+"-connect",root)
    shell("input","keyevent","4")
    wait_for("ตั้งค่า","android.widget.TextView")
    print("PASS", key, flush=True)

try:
    shell("settings","put","system","accelerometer_rotation","0")
    shell("settings","put","system","user_rotation","0")
    for case in [("phone","360x800","1.0"),("tablet-portrait","800x1280","1.0"),("tablet-landscape","1280x800","1.0"),("large-text","360x800","1.3")]:
        run_case(*case)
finally:
    shell("am","force-stop",PKG)
    shell("wm","size","reset")
    shell("wm","density","reset")
    shell("settings","put","system","font_scale","1.0")
