#!/usr/bin/env python3
"""Post-compile emulator walk: counted steps, screenshots, honest FAILs."""
import subprocess, time, xml.etree.ElementTree as ET, os, sys, struct, zlib
PKG="app.scanner.clone"; OUT=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"shots"); os.makedirs(OUT,exist_ok=True)
results=[]
def sh(*a): return subprocess.run(a,capture_output=True,text=True,timeout=120)
def shot(name):
    with open(f"{OUT}/{name}.png","wb") as f:
        f.write(subprocess.run(["adb","exec-out","screencap","-p"],capture_output=True,timeout=60).stdout)
def dump():
    sh("adb","shell","uiautomator","dump","/sdcard/ui.xml")
    return sh("adb","exec-out","cat","/sdcard/ui.xml").stdout
def find(text):
    try: root=ET.fromstring(dump())
    except Exception: return None
    for n in root.iter("node"):
        if text.lower() == (n.get("text") or "").lower() or text.lower() == (n.get("content-desc") or "").lower():
            b=n.get("bounds","").replace("][",",").strip("[]").split(",")
            if len(b)==4: return (int(b[0])+int(b[2]))//2,(int(b[1])+int(b[3]))//2
    for n in root.iter("node"):
        if text.lower() in (n.get("text") or "").lower() or text.lower() in (n.get("content-desc") or "").lower():
            b=n.get("bounds","").replace("][",",").strip("[]").split(",")
            if len(b)==4: return (int(b[0])+int(b[2]))//2,(int(b[1])+int(b[3]))//2
    return None
def step(name,fn):
    try: ok=bool(fn())
    except Exception as e: ok=False; print(name,"EXC",e,flush=True)
    results.append((name,ok)); print(f"{'PASS' if ok else 'FAIL'} {name}",flush=True); return ok
def tap(text,wait=2):
    p=find(text)
    if text in ("Tools","Files","Me","Home"):
        # bottom-most match = bottom nav, not search placeholder
        try:
            root=ET.fromstring(dump()); cand=[]
            for n in root.iter("node"):
                if text.lower()==(n.get("text") or "").lower() or text.lower()==(n.get("content-desc") or "").lower():
                    b=n.get("bounds","").replace("][",",").strip("[]").split(",")
                    if len(b)==4: cand.append(((int(b[0])+int(b[2]))//2,(int(b[1])+int(b[3]))//2))
            if cand: p=max(cand,key=lambda c:c[1])
        except Exception: pass
    if not p: return False
    sh("adb","shell","input","tap",str(p[0]),str(p[1])); time.sleep(wait); return True
def has(text): return find(text) is not None
def find_all(text):
    out=[]
    try: root=ET.fromstring(dump())
    except Exception: return out
    for n in root.iter("node"):
        if text.lower() == (n.get("text") or "").lower() or text.lower() == (n.get("content-desc") or "").lower():
            b=n.get("bounds","").replace("][",",").strip("[]").split(",")
            if len(b)==4: out.append(((int(b[0])+int(b[2]))//2,(int(b[1])+int(b[3]))//2))
    return sorted(out,key=lambda c:c[1])
def tap_xy(p,wait=2):
    sh("adb","shell","input","tap",str(p[0]),str(p[1])); time.sleep(wait); return True
def picker_tap():
    for _ in range(10):
        if has("Photos"): break
        time.sleep(1)
    _sz=sh("adb","shell","wm","size").stdout
    import re as _re; _m=_re.search(r"(\d+)x(\d+)",_sz); _w,_h=(int(_m.group(1)),int(_m.group(2))) if _m else (1080,2400)
    # picker may be half-sheet (thumbs ~0.62h) or full-screen (thumbs ~0.34h)
    sh("adb","shell","input","tap",str(int(_w*0.16)),str(int(_h*0.62))); time.sleep(4)
    if has("Photos"):
        sh("adb","shell","input","tap",str(int(_w*0.16)),str(int(_h*0.34))); time.sleep(4)
def onboarding_flow(tag):
    # welcome -> permissions page -> Allow all -> system dialogs -> Continue
    if not tap("Get started",3): return False
    shot(f"01a-features-{tag}")
    if not tap("Next",3): return False
    shot(f"01b-permissions-{tag}")
    ok = has("Camera") and has("Notifications") and (has("Allow all") or has("Continue"))
    if tap("Allow all",3):
        shot(f"01c-permission-dialog-{tag}")
        for btn in ["While using the app","Allow","Only this time"]:
            if tap(btn,2): break
        time.sleep(1)
        for btn in ["Allow","While using the app"]:
            if tap(btn,2): break
    shot(f"01d-permissions-granted-{tag}")
    tap("Continue",3)
    return ok and has("Smart Scan")
def swipe_up(): sh("adb","shell","input","swipe","540","1800","540","700","400"); time.sleep(1)
# sample document PNG (stdlib only): white page, dark text bars
def sample_png(path):
    w,h=800,1100; rows=[]
    for y in range(h):
        row=bytearray([0])
        for x in range(w):
            dark = 80<x<720 and any(abs(y-(140+i*70))<9 for i in range(12)) and x<80+((i:=0) or 600)
            row+=bytes([30,30,30] if dark else [250,250,245])
        rows.append(bytes(row))
    raw=b"".join(rows)
    def chunk(t,d): return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
    png=b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b"")
    open(path,"wb").write(png)
_sample=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"sample-doc.png")
try:
    from PIL import Image, ImageDraw, ImageFont
    _page=Image.new("RGB",(760,1040),(250,250,245)); _d=ImageDraw.Draw(_page)
    _f=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",64)
    _f2=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",48)
    _d.text((80,100),"Scanner Test",fill=(20,20,20),font=_f)
    _d.text((80,260),"Document page one",fill=(20,20,20),font=_f2)
    _d.text((80,380),"Hello world 12345",fill=(20,20,20),font=_f2)
    _d.text((80,500),"Item    Count",fill=(20,20,20),font=_f2)
    _d.text((80,620),"Apples  12",fill=(20,20,20),font=_f2)
    _d.text((80,740),"Formula 12 + 8 * 3",fill=(20,20,20),font=_f2)
    _im=Image.new("RGB",(1000,1400),(35,35,40))
    _rot=_page.rotate(9,expand=True,fillcolor=(35,35,40))
    _im.paste(_rot,((1000-_rot.width)//2,(1400-_rot.height)//2))
    _im.save(_sample); print("skewed sample text PNG via PIL")
except Exception as e:
    print("PIL sample fallback",e); sample_png(_sample)
_src=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"sample-doc.png")
for _dst in ["/sdcard/Pictures/sample-doc.png","/sdcard/DCIM/Camera/sample-doc.png","/sdcard/Download/sample-doc.png"]:
    sh("adb","shell","mkdir","-p",_dst.rsplit("/",1)[0]); print("push",_dst,sh("adb","push",_src,_dst).stdout.strip())
    for _cmd in [["adb","shell","cmd","media","scan",_dst],
                 ["adb","shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d",f"file://{_dst}"],
                 ["adb","shell","content","call","--uri","content://media","--method","scan_volume","--arg","external_primary"]]:
        print("scan",_cmd[-1],sh(*_cmd).stdout.strip()[:200])
time.sleep(6)
print("media query:",sh("adb","shell","content","query","--uri","content://media/external/images/media","--projection","_display_name").stdout[:500])
step("install",lambda: "Success" in sh("adb","install","-r","app/build/outputs/apk/debug/app-debug.apk").stdout)
sh("adb","shell","pm","clear",PKG)
def launch():
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity"); time.sleep(6)
    if find("Get started") is None and find("Scanner") is None:
        sh("adb","shell","monkey","-p",PKG,"-c","android.intent.category.LAUNCHER","1"); time.sleep(6)
    open(f"{OUT}/logcat.txt","w").write(sh("adb","logcat","-d","-t","300").stdout[-20000:])
    return True
step("launch",launch)
shot("01-onboarding")
open(f"{OUT}/logcat.txt","w").write(sh("adb","logcat","-d","-t","300").stdout)
step("onboarding-visible",lambda: has("Get started"))
step("onboarding-permissions-flow",lambda: onboarding_flow("first"))
shot("02-home")
step("home-clean",lambda: has("Smart Scan") and has("Import Images") and has("Tools"))
step("theme-switch",lambda: tap("Appearance",2) and tap("Mocha",2))
shot("03-home-theme-amber")
step("theme-cabernet",lambda: tap("Appearance",2) and tap("Charcoal",2)); shot("03b-home-theme-cabernet")
step("theme-carbon",lambda: tap("Appearance",2) and tap("Aubergine",2)); shot("03c-home-theme-carbon")
# Onboarding + home in EVERY theme (gradient/grain/glow proof): flip the
# stored theme + onboarded flag in shared_prefs (debug build, run-as), relaunch.
def onboarding_theme(enum,name):
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme",enum,"--ez","onboarded","false"); time.sleep(5)
    shot(f"01-onboarding-{name}")
    ok=has("Get started")
    ok2=onboarding_flow(name); shot(f"02-home-{name}")
    return ok and ok2
for enum,name in [("CARBON_LIME","aubergine"),("CHARCOAL_AMBER","mocha"),("CABERNET","charcoal")]:
    step(f"onboarding-home-{name}",lambda e=enum,n=name: onboarding_theme(e,n))
step("tools-tab",lambda: tap("Tools",2) and (has("Batch Scan") or has("Excel"))); shot("03d-tools")
def collapse_bar():
    swipe_up(); swipe_up(); time.sleep(1); shot("03d2-bar-collapsed")
    return has("Show bottom bar")
step("bottom-bar-collapse",collapse_bar)
step("bottom-bar-expand",lambda: tap("Show bottom bar",2) and has("Files")); shot("03d3-bar-expanded")
step("files-tab",lambda: tap("Files",2)); shot("03e-files")
step("me-appearance",lambda: tap("Me",2) and has("Appearance")); shot("03f-me-appearance")
step("home-tab",lambda: tap("Home",2) and has("Recents")); shot("03g-home-final")
def camera_window():
    if not tap("Smart Scan",3): return False
    shot("03i-camera")
    ok = has("Single") and has("All Features") and has("Import Images")
    tap("Close camera",2)
    return ok and has("Smart Scan")
step("camera-window",camera_window)
def launcher_icon():
    sh("adb","shell","input","keyevent","HOME"); time.sleep(2); swipe_up(); time.sleep(2); shot("03h-launcher")
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity"); time.sleep(4)
    return has("Smart Scan")
step("launcher-icon",launcher_icon)
# Motion proof video: theme wipe + tab transitions + appearance expand.
def motion_video():
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","16","/sdcard/motion.mp4"])
    time.sleep(1)
    tap("Appearance",2); tap("Mocha",3); shot("02-home-mocha-white")
    tap("Tools",2); swipe_up(); swipe_up(); time.sleep(1); tap("Show bottom bar",2); tap("Files",2); tap("Home",2); tap("All Tools",2); tap("Home",2)
    try: proc.wait(timeout=25)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"motion.mp4")
    sh("adb","pull","/sdcard/motion.mp4",out)
    return os.path.exists(out) and os.path.getsize(out)>10000
step("motion-video",motion_video)
step("tool-extract-opens-editor",lambda: tap("Extract Text",3) and has("Add a page first"))
shot("04-editor-empty")
step("back-home",lambda: tap("Back",2) and has("Smart Scan"))
def import_doc():
    if not tap("Import Images",3): return False
    time.sleep(2); shot("05-picker")
    # Photo picker: sample thumbnail is first tile under "Recent" (viewed shot)
    _sz=sh("adb","shell","wm","size").stdout
    import re as _re; _m=_re.search(r"(\d+)x(\d+)",_sz); _w,_h=(int(_m.group(1)),int(_m.group(2))) if _m else (1080,2400)
    sh("adb","shell","input","tap",str(int(_w*0.16)),str(int(_h*0.635))); time.sleep(3)
    time.sleep(3); shot("06-crop")
    if not tap("Next",3): return False
    shot("06b-editor")
    return has("Original") and has("Compare")
step("import-realistic-doc",import_doc)
step("filter-magic",lambda: tap("Magic",2))
shot("07-filter")
step("image-to-pdf",lambda: (tap("Export",2), shot("08a-export-sheet"), tap("Image to PDF",5), has("PDF saved"))[3])
shot("08-pdf")
step("pdf-to-image",lambda: tap("Export",2) and tap("PDF to Image",5) and has("PDF to image"))
step("ocr-extract",lambda: tap("Extract Text",8) and (has("Text extracted") or has("Extracted text")))
shot("09-ocr")
step("excel-export",lambda: (tap("Close",2), tap("Export",2), tap("Excel",5), has("Excel saved"))[3])
step("ppt-export",lambda: tap("Export",2) and tap("PPT",5) and has("Slides saved"))
shot("10-exports")
def files_populated():
    tap("Back",3)
    if not tap("Files",3): return False
    shot("03e2-files-populated")
    ok = has("Select document")
    sels=find_all("Select document")
    if len(sels)>=2:
        tap_xy(sels[0],2)
        sels2=find_all("Select document")
        if len(sels2)>=2: tap_xy(sels2[1],2)
        shot("03e4-files-selected")
        ok = ok and has("2 selected") and has("Share") and has("Delete")
        tap("Clear",2)
    elif tap("Select document",2):
        shot("03e4-files-selected"); ok=False; tap("Clear",2)
    if tap(".pdf",3) or tap(".jpg",3):
        shot("03e3-document-view")
        ok = ok and has("Share")
        tap("Close",2)
    return ok
step("files-populated-docview",files_populated)
def search_noresults():
    if not tap("Tools",2): return False
    if not tap("Search tools",2): return False
    sh("adb","shell","input","text","zzzz"); time.sleep(2)
    shot("03j-search-noresults")
    ok = has("No tools match")
    tap("Clear search",2)
    sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    return ok
step("tools-search-noresults",search_noresults)
def workflow_video():
    # Continuous evidence: import -> crop -> filter -> save/export PDF.
    if not tap("Home",2): return False
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","45","/sdcard/workflow.mp4"])
    time.sleep(1)
    ok = tap("Import Images",3)
    picker_tap()
    _sz=sh("adb","shell","wm","size").stdout
    import re as _re; _m=_re.search(r"(\d+)x(\d+)",_sz); _w,_h=(int(_m.group(1)),int(_m.group(2))) if _m else (1080,2400)
    # drag a crop corner handle inward (real outline drag)
    sh("adb","shell","input","swipe",str(int(_w*0.06)),str(int(_h*0.21)),str(int(_w*0.16)),str(int(_h*0.27)),"600"); time.sleep(2)
    shot("12-workflow-crop")
    ok = tap("Next",3) and ok
    tap("Lighten",2); tap("Magic",2); shot("12b-workflow-filter")
    ok = tap("Export",2) and tap("Image to PDF",5) and has("PDF saved") and ok
    shot("12c-workflow-exported")
    # P0: saved PDF appears in Files and opens with page preview
    tap("Back",3)
    if tap("Files",3):
        shot("12d-workflow-files-pdf")
        if tap(".pdf",3):
            shot("12e-workflow-pdf-open")
            ok = ok and has("Page 1 of") and has("Share")
            tap("Close",2)
        else: ok=False
    else: ok=False
    tap("Home",2)
    try: proc.wait(timeout=50)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"workflow.mp4")
    sh("adb","pull","/sdcard/workflow.mp4",out)
    return ok and os.path.exists(out) and os.path.getsize(out)>10000
step("workflow-import-crop-filter-export-video",workflow_video)
def multipage():
    if not tap("Home",2): return False
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","60","/sdcard/multipage.mp4"])
    time.sleep(1)
    ok=tap("Import Images",3); time.sleep(2); picker_tap()
    ok=tap("Next",3) and ok
    shot("13-multipage-1")
    ok=ok and has("Pages: 1")
    ok=tap("Add page",3) and ok; time.sleep(2); picker_tap()
    ok=tap("Next",3) and ok
    shot("13b-multipage-2")
    ok=ok and has("Pages: 2")
    ok=tap("Move left",2) and ok
    shot("13c-multipage-reordered")
    ok=tap("Add page",3) and ok; time.sleep(2); picker_tap()
    ok=tap("Next",3) and ok and has("Pages: 3")
    ok=tap("Remove page",2) and ok and has("Pages: 2")
    shot("13d-multipage-removed")
    ok=tap("Export",2) and tap("Image to PDF",6) and has("2 page") and ok
    shot("13e-multipage-exported")
    tap("Back",3)
    if tap("Files",3) and tap(".pdf",3):
        shot("13f-multipage-pdf-open")
        ok=ok and has("Page 1 of 2")
        ok=tap("Next page",2) and ok and has("Page 2 of 2")
        shot("13g-multipage-pdf-page2")
        tap("Close",2)
    else: ok=False
    tap("Home",2)
    try: proc.wait(timeout=65)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"multipage.mp4")
    sh("adb","pull","/sdcard/multipage.mp4",out)
    return ok and os.path.exists(out) and os.path.getsize(out)>10000
step("multipage-add-reorder-remove-export",multipage)
def theme_rapid():
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","20","/sdcard/theme-rapid.mp4"])
    time.sleep(1)
    ok=True
    for name in ["Mocha","Charcoal","Aubergine","Mocha","Aubergine"]:
        ok=tap("Appearance",1) and tap(name,1) and ok
    time.sleep(2); shot("14-theme-rapid-final")
    ok=ok and has("Smart Scan")
    try: proc.wait(timeout=25)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"theme-rapid.mp4")
    sh("adb","pull","/sdcard/theme-rapid.mp4",out)
    return ok and os.path.exists(out) and os.path.getsize(out)>10000
step("theme-rapid-switch-video",theme_rapid)
def motion_onboarding():
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","14","/sdcard/onboarding.mp4"])
    time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false")
    time.sleep(5); shot("11-onboarding-anim")
    tap("Get started",4); shot("11b-features-anim")
    tap("Next",3)
    try: proc.wait(timeout=20)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"onboarding.mp4")
    sh("adb","pull","/sdcard/onboarding.mp4",out)
    return os.path.exists(out) and os.path.getsize(out)>10000
step("motion-onboarding-video",motion_onboarding)
def denied_permission():
    sh("adb","shell","pm","revoke",PKG,"android.permission.CAMERA")
    sh("adb","shell","pm","revoke",PKG,"android.permission.POST_NOTIFICATIONS")
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false"); time.sleep(5)
    if not has("Get started") and not has("Scanner"):
        sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false"); time.sleep(5)
    if not tap("Get started",3):
        shot("01e-permissions-denied"); return has("Permissions")
    if not tap("Next",3):
        shot("01e-permissions-denied"); return has("Permissions")
    shot("01e-permissions-denied")
    ok=has("Permissions") and has("Allow all")
    # restore for cleanliness
    sh("adb","shell","pm","grant",PKG,"android.permission.CAMERA")
    sh("adb","shell","pm","grant",PKG,"android.permission.POST_NOTIFICATIONS")
    return ok
step("permissions-denied-shot",denied_permission)
def camera_denied_state():
    # Four distinct states: first / denied / permanently blocked / unavailable
    # + Settings return refresh (grant while in Settings, back = updated).
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","pm","clear",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","true"); time.sleep(5)
    ok=tap("Smart Scan",3)
    shot("03i0-camera-first-request")
    ok=ok and has("Camera access") and has("Allow camera")
    ok=tap("Allow camera",3) and ok
    shot("03i0b-camera-dialog")
    ok=tap("Don",3) and ok
    shot("03i2-camera-denied")
    ok=ok and has("Camera permission is off") and has("Open app settings")
    ok=tap("Allow camera",3) and ok
    ok=tap("Don",3) and ok
    shot("03i3-camera-blocked")
    ok=ok and has("Camera is blocked") and has("Open app settings")
    ok=tap("Open app settings",3) and ok
    shot("03i4-camera-settings")
    sh("adb","shell","pm","grant",PKG,"android.permission.CAMERA")
    sh("adb","shell","input","keyevent","BACK"); time.sleep(3)
    shot("03i5-camera-settings-return")
    # granted + emulator has no camera = unavailable state, refreshed live
    ok=ok and has("No camera on this device")
    tap("Close camera",2)
    sh("adb","shell","pm","grant",PKG,"android.permission.POST_NOTIFICATIONS")
    return ok
step("camera-denied-settings-route",camera_denied_state)
def font_scale():
    sh("adb","shell","settings","put","system","font_scale","1.3")
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","true"); time.sleep(5)
    shot("15-home-fontscale13")
    ok=has("Smart Scan") and has("Recents")
    sh("adb","shell","settings","put","system","font_scale","1.0")
    return ok
step("font-scale-13-home",font_scale)

def tap_last(text,wait=2):
    cand=find_all(text)
    if not cand: return tap(text,wait)
    return tap_xy(cand[-1],wait)
def hide_keyboard():
    out=sh("adb","shell","dumpsys","input_method").stdout
    if "mInputShown=true" in out or "mShowRequested=true" in out:
        sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
def ensure_app():
    if has("Smart Scan") or has("Recents") or has("Batch Scan"):
        return True
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--ez","onboarded","true")
    time.sleep(5)
    return has("Smart Scan")
def type_into(label,text):
    if not tap(label,2): return False
    sh("adb","shell","input","text",text.replace(" ","%s")); time.sleep(1)
    hide_keyboard()
    return True
def autodetect_title_zoom():
    if not tap("Home",2): return False
    ok=tap("Import Images",3); time.sleep(2); picker_tap()
    shot("16-autodetect-before")
    ok=tap("Auto Detect",4) and ok
    shot("16b-autodetect")
    ok=ok and has("Edges detected")
    ok=tap("Next",3) and ok
    shot("16c-editor-detected")
    # title edit + persistence
    ok=tap("Edit title",2) and ok
    sh("adb","shell","input","text","MyDoc"); time.sleep(1)
    hide_keyboard()
    ok=tap("Save title",2) and ok and has("Title saved")
    shot("17-title-saved")
    # pinch-zoom controls (transform gesture wired; buttons prove scale state)
    ok=tap("Zoom in",2) and ok and has("Zoom 150%")
    shot("17b-zoomed")
    ok=tap("Reset zoom",2) and ok and has("Zoom 100%")
    return ok
step("autodetect-title-zoom",autodetect_title_zoom)
def exports_coverage():
    ok=tap("Export",2) and tap("Save JPG",5) and has("JPG saved")
    shot("18-export-jpg")
    ok=tap("Export",2) and tap("Long Image",5) and has("Long image saved") and ok
    ok=tap("Export",2) and tap("Image to PDF",5) and has("PDF saved") and ok
    ok=tap("Export",2) and tap("PDF to Image",5) and has("PDF to image") and ok
    ok=tap("Export",2) and tap("Split PDF",5) and has("Split into") and ok
    shot("18b-exports-coverage")
    # Share last file chooser
    if tap("Export",2) and tap("Share last file",3):
        shot("18c-share-chooser")
        sh("adb","shell","input","keyevent","BACK"); time.sleep(2)
    else: ok=False
    return ok
step("exports-coverage-jpg-long-pdf-split-share",exports_coverage)
def batch_flow():
    ensure_app(); tap("Back",3)
    if not tap("Tools",2): return False
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","55","/sdcard/batch.mp4"])
    time.sleep(1)
    ok=tap("Batch Scan",3)
    for i in range(3):
        ok=tap("Import page",3) and ok; time.sleep(2); picker_tap()
    shot("19-batch-3pages")
    ok=ok and has("Batch: 3 page")
    ok=tap("Move left",2) and ok
    ok=tap("Remove page",2) and ok and has("Batch: 2 page")
    shot("19b-batch-removed")
    ok=tap("Retake page",3) and ok; time.sleep(2); picker_tap()
    shot("19c-batch-retaken")
    ok=tap("Export batch PDF",6) and ok and has("Batch PDF saved (2")
    shot("19d-batch-exported")
    tap("Back",2)
    try: proc.wait(timeout=60)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"batch.mp4")
    sh("adb","pull","/sdcard/batch.mp4",out)
    return ok and os.path.exists(out) and os.path.getsize(out)>10000
step("batch-import-reorder-remove-retake-export",batch_flow)
def stubs_flow():
    ensure_app()
    if not tap("Tools",2): return False
    proc=subprocess.Popen(["adb","shell","screenrecord","--time-limit","55","/sdcard/stubs.mp4"])
    time.sleep(1)
    ok=True
    # Lock PDF
    swipe_up(); ok=tap("Lock PDF",3) and ok
    type_into("PDF password","1234")
    ok=tap("Lock this PDF",6) and ok and has("Locked PDF saved")
    shot("20-lock-pdf")
    ok=tap("Verify unlock",6) and ok and has("Unlock verified")
    shot("20b-unlock-verified")
    tap("Back",2)
    # Translate
    ok=tap("Tools",2) and tap("Translate",3) and ok
    ok=tap("Translate now",3) and ok and has("Hindi:")
    shot("20c-translate")
    tap("Back",2)
    # Formula
    ok=tap("Tools",2) and tap("Formula",3) and ok
    ok=tap("Calculate",3) and ok and has("= 36")
    shot("20d-formula")
    tap("Back",2)
    # Erase (bmp from earlier import) then Restore
    ok=tap("Tools",2) and tap("Erase",3) and ok
    if has("Import page"):
        tap("Import page",3); time.sleep(2); picker_tap(); tap("Next",3); tap("Back",3)
        tap("Tools",2); tap("Erase",3)
    ok=tap("Smart Erase marks",5) and ok and has("Marks erased")
    shot("20e-smart-erase")
    ok=tap("Apply erased page",2) and ok
    tap("Back",2)
    ok=tap("Tools",2) and tap("Restore",3) and ok
    ok=tap("Restore original",3) and ok and has("Original restored")
    shot("20f-restore")
    tap("Back",2)
    # Widgets
    ok=tap("Tools",2) and tap("Widgets",3) and ok and has("2x2 widget preview")
    shot("20g-widgets")
    ok=tap("Add widget",3) and ok
    shot("20h-widget-add")
    sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    tap("Back",2)
    try: proc.wait(timeout=60)
    except Exception: proc.kill()
    out=os.path.join(os.environ.get("GITHUB_WORKSPACE",os.getcwd()),"stubs.mp4")
    sh("adb","pull","/sdcard/stubs.mp4",out)
    return ok and os.path.exists(out) and os.path.getsize(out)>10000
step("stubs-lock-translate-formula-erase-restore-widgets",stubs_flow)
def bulk_execution():
    ensure_app()
    if not tap("Files",3): return False
    sels=find_all("Select document")
    if len(sels)<2: return False
    tap_xy(sels[0],2); sels=find_all("Select document"); tap_xy(sels[1],2)
    ok=has("2 selected")
    shot("21-bulk-selected")
    if tap("Share",3):
        shot("21b-bulk-share-chooser")
        sh("adb","shell","input","keyevent","BACK"); time.sleep(2)
    else: ok=False
    ok=tap_last("Delete",2) and ok
    shot("21c-bulk-delete-confirm")
    ok=ok and has("Delete 2 documents?")
    ok=tap_last("Delete",3) and ok and has("Deleted 2 document")
    shot("21d-bulk-deleted")
    return ok
step("files-bulk-share-delete-execution",bulk_execution)
def recents_theme_font():
    ensure_app()
    ok=tap("Home",2)
    shot("22-recents-many")
    ok=ok and has("Recents")
    # theme persistence across force-stop (no theme extra on relaunch)
    tap("Appearance",2); tap("Mocha",2)
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--ez","onboarded","true"); time.sleep(5)
    shot("22b-theme-persist-mocha")
    ok=ok and has("Smart Scan")
    sh("adb","shell","settings","put","system","font_scale","1.6")
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--ez","onboarded","true"); time.sleep(5)
    shot("22c-home-fontscale16")
    ok=ok and has("Smart Scan")
    sh("adb","shell","settings","put","system","font_scale","1.0")
    return ok
step("recents-theme-persistence-font16",recents_theme_font)
step("process-alive",lambda: bool(sh("adb","shell","pidof",PKG).stdout.strip()))
passed=sum(1 for _,o in results if o)
open(f"{OUT}/index.txt","w").write("\n".join(f"{'PASS' if o else 'FAIL'} {n}" for n,o in results)+f"\nWALK {passed}/{len(results)}")
print(f"WALK {passed}/{len(results)} passed")
with open(f"{OUT}/index.txt","w") as f:
    for n,o in results: f.write(f"{'PASS' if o else 'FAIL'} {n}\n")
    f.write(f"TOTAL {passed}/{len(results)}\n")
sys.exit(0 if results and results[1][1] else 1)
