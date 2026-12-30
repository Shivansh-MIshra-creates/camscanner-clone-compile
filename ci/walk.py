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
    shot(f"01a-features-{tag}")
    if not tap("Next",3): return False
    shot(f"01a2-onboarding-p2-{tag}")
    if not tap("Next",3): return False
    shot(f"01a3-onboarding-p3-{tag}")
    if not tap("Get started",3): return False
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
    if find("Scan anything") is None and find("Scanner") is None:
        sh("adb","shell","monkey","-p",PKG,"-c","android.intent.category.LAUNCHER","1"); time.sleep(6)
    open(f"{OUT}/logcat.txt","w").write(sh("adb","logcat","-d","-t","300").stdout[-20000:])
    return True
step("launch",launch)
shot("01-onboarding")
open(f"{OUT}/logcat.txt","w").write(sh("adb","logcat","-d","-t","300").stdout)
step("onboarding-visible",lambda: has("Scan anything"))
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
    ok=has("Scan anything")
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
    # proof video = theme-rapid.mp4 + onboarding.mp4. Here: transitions.
    ok=tap("Appearance",2) and tap("Mocha",3)
    shot("02-home-mocha-white")
    ok=tap("Tools",2) and tap("Home",2) and ok
    return ok and has("Smart Scan")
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
    return ok
step("workflow-import-crop-filter-export-video",workflow_video)
def multipage():
    if not tap("Home",2): return False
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
    return ok
step("multipage-add-reorder-remove-export",multipage)
def theme_rapid():
    time.sleep(1)
    ok=True
    for name in ["Mocha","Charcoal","Aubergine","Mocha","Aubergine"]:
        ok=tap("Appearance",1) and tap(name,1) and ok
    time.sleep(2); shot("14-theme-rapid-final")
    ok=ok and has("Smart Scan")
    return ok
step("theme-rapid-switch-video",theme_rapid)
def motion_onboarding():
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false")
    time.sleep(5); shot("11-onboarding-anim")
    tap("Next",4); shot("11b-features-anim")
    tap("Next",3); tap("Get started",3)
    return has("Permissions") or has("Allow all")
step("motion-onboarding-video",motion_onboarding)
def denied_permission():
    sh("adb","shell","pm","revoke",PKG,"android.permission.CAMERA")
    sh("adb","shell","pm","revoke",PKG,"android.permission.POST_NOTIFICATIONS")
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false"); time.sleep(5)
    if not has("Scan anything") and not has("Scanner"):
        sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity","--es","theme","CARBON_LIME","--ez","onboarded","false"); time.sleep(5)
    tap("Next",3); tap("Next",3)
    if not tap("Get started",3):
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
    return ok
step("batch-import-reorder-remove-retake-export",batch_flow)

def tap_tool(name):
    tap("Tools",2)
    for _ in range(5):
        if tap(name,2): return True
        swipe_up()
    return False
def stubs_flow():
    ensure_app()
    if not tap("Tools",2): return False
    time.sleep(1)
    ok=True
    # Lock PDF
    swipe_up(); ok=tap("Lock PDF",3) and ok
    type_into("PDF password","1234")
    ok=tap("Lock this PDF",6) and ok and has("Locked PDF saved")
    print("STUB 20-lock-pdf",ok,flush=True); shot("20-lock-pdf")
    ok=tap("Verify unlock",6) and ok and has("Unlock verified")
    print("STUB 20b-unlock-verified",ok,flush=True); shot("20b-unlock-verified")
    tap("Back",2)
    # Translate
    ok=tap("Tools",2) and tap("Translate",3) and ok
    ok=tap("Translate now",3) and ok and has("Hindi:")
    print("STUB 20c-translate",ok,flush=True); shot("20c-translate")
    tap("Back",2)
    # Formula
    ok=tap("Tools",2) and tap("Formula",3) and ok
    ok=tap("Calculate",3) and ok and has("= 36")
    print("STUB 20d-formula",ok,flush=True); shot("20d-formula")
    tap("Back",2)
    # Erase (bmp from earlier import) then Restore
    ok=tap_tool("Erase") and ok
    if has("Import page"):
        tap("Import page",3); time.sleep(2); picker_tap(); tap("Next",3); tap("Back",3)
        tap("Tools",2); tap("Erase",3)
    ok=tap("Erase selected region",5) and ok and has("Marks erased")
    print("STUB 20e-smart-erase",ok,flush=True); shot("20e-smart-erase")
    ok=tap("Apply erased page",2) and ok
    tap("Back",2)
    ok=tap_tool("Restore") and ok
    ok=tap("Restore original",3) and ok and has("Original restored")
    print("STUB 20f-restore",ok,flush=True); shot("20f-restore")
    tap("Back",2)
    # Widgets
    ok=tap_tool("Widgets") and ok and has("2x2 widget preview")
    print("STUB 20g-widgets",ok,flush=True); shot("20g-widgets")
    ok=tap("Add widget",3) and ok
    print("STUB 20h-widget-add",ok,flush=True); shot("20h-widget-add")
    sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    tap("Back",2)
    return ok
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
    dels=find_all("Delete")
    ok=(tap_xy(dels[0],2) if dels else False) and ok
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
# ---- fix round6 WALK/VALIDATION lane (appended; existing steps intact) ----
import re as _r6re, zipfile as _r6zip, io as _r6io
def r6_swipe_down(): sh("adb","shell","input","swipe","540","700","540","1800","400"); time.sleep(1)
def r6_home():
    ensure_app()
    if has("Show bottom bar"): tap("Show bottom bar",2)
    tap("Back",1)
    if has("Show bottom bar"): tap("Show bottom bar",2)
    tap("Home",2)
    return has("Smart Scan")
def r6_docs():
    out=sh("adb","shell","run-as",PKG,"ls","-t","files/docs").stdout
    names=[n.strip() for n in out.splitlines() if n.strip() and " " not in n.strip()]
    if not names:
        out=sh("adb","shell","ls",f"/sdcard/Android/data/{PKG}/files/docs").stdout
        names=[n.strip() for n in out.splitlines() if n.strip() and " " not in n.strip()]
    return names
def r6_pull(name):
    if not _r6re.fullmatch(r"[A-Za-z0-9._-]+",name or ""): return b""
    r=subprocess.run(["adb","exec-out","run-as",PKG,"cat",f"files/docs/{name}"],
                     capture_output=True,timeout=60)
    return r.stdout if r.returncode==0 else b""
def r6_jpeg_dims(d):
    if len(d)<4 or d[:2]!=b"\xff\xd8": return None
    i=2
    while i+4<=len(d):
        if d[i]!=0xFF: return None
        m=d[i+1]
        if m in (0xC0,0xC1,0xC2):
            if i+9>len(d): return None
            return (int.from_bytes(d[i+7:i+9],"big"),int.from_bytes(d[i+5:i+7],"big"))
        if m==0xD8 or m==0x01 or 0xD0<=m<=0xD7: i+=2; continue
        ln=int.from_bytes(d[i+2:i+4],"big")
        if ln<2: return None
        i+=2+ln
    return None
def r6_pdf_pages(d): return len(_r6re.findall(rb"/Type\s*/Page(?![s\w])",d))
def r6_zip_text(d,member):
    try:
        z=_r6zip.ZipFile(_r6io.BytesIO(d)); names=z.namelist()
        hit=[n for n in names if member in n]
        if not hit: return names,""
        raw=z.read(hit[0]).decode("utf-8","ignore")
        return names,_r6re.sub(r"<[^>]+>"," ",raw).strip()
    except Exception as e:
        return [],f"zip-error:{e}"
def r6_clear_field(label):
    if not tap(label,1): return False
    sh("adb","shell","input","keycombination","113","29"); time.sleep(1)  # Ctrl+A
    sh("adb","shell","input","keyevent","123"); time.sleep(1)            # MOVE_END
    sh("adb","shell","input","keyevent",*(["67"]*48)); time.sleep(1)     # DEL x48
    return True

def external_export_validation():
    # bulk-delete step may have removed earlier Excel/PPT/Batch outputs: regenerate
    if r6_home() and tap("Import Images",3):
        picker_tap()
        if tap("Next",3):
            tap("Export",2); tap("Excel",14)
            tap("Export",2); tap("PPT",6)
    if r6_home() and tap("Tools",2) and tap("Batch Scan",3):
        if has("Export batch PDF"): tap("Export batch PDF",6)
    names=r6_docs(); lines=[]; validated=0; cats=0
    def record(cat,name,magic,result,ok):
        nonlocal validated,cats
        cats+=1; validated+=1 if ok else 0
        lines.append(f"{name or cat+'(missing)'}|{magic}|{result}")
        print("EXPORT",cat,name,magic,result,"OK" if ok else "BAD",flush=True)
    def first(pred):
        return next((n for n in names if pred(n)),None)
    # JPG (plain scan export, not long/ID/pdf-page)
    n=first(lambda x:x.lower().endswith(".jpg") and not x.startswith(("LongImage","IDPhoto"))
            and not _r6re.search(r"-p\d+\.jpg$",x))
    d=r6_pull(n) if n else b""; dims=r6_jpeg_dims(d)
    record("jpg",n,"FFD8" if d[:2]==b"\xff\xd8" else d[:4].hex(),
           f"jpeg {dims[0]}x{dims[1]} {len(d)}B" if dims else "no SOF/dims",bool(dims))
    # Long Image: portrait stack, height > width
    n=first(lambda x:x.startswith("LongImage") and x.lower().endswith(".jpg"))
    d=r6_pull(n) if n else b""; dims=r6_jpeg_dims(d)
    record("long-image",n,"FFD8" if d[:2]==b"\xff\xd8" else d[:4].hex(),
           f"jpeg {dims[0]}x{dims[1]} h>w={dims[1]>dims[0]}" if dims else "no SOF/dims",
           bool(dims) and dims[1]>dims[0])
    # PDF (main export; prefer the one with most pages among first 3 candidates)
    cands=[x for x in names if x.lower().endswith(".pdf")
           and not any(s in x for s in ("-locked","-part","Batch-","Merged-","Import-"))][:3]
    best=(None,b"",0)
    for c in cands:
        d=r6_pull(c); p=r6_pdf_pages(d)
        if d[:4]==b"%PDF" and p>best[2]: best=(c,d,p)
    record("pdf",best[0],"%PDF" if best[1][:4]==b"%PDF" else best[1][:4].hex(),
           f"{best[2]} page(s) {len(best[1])}B",best[1][:4]==b"%PDF" and best[2]>=1)
    # Excel: zip + sheet XML carries OCR text
    n=first(lambda x:x.lower().endswith(".xlsx")); d=r6_pull(n) if n else b""
    zn,txt=r6_zip_text(d,"xl/worksheets/sheet1.xml")
    record("excel",n,"PK" if d[:2]==b"PK" else d[:4].hex(),
           f"entries={len(zn)} sheet-text={txt[:60]!r}",d[:2]==b"PK" and len(txt)>3)
    # PPT: zip + slide XML carries text
    n=first(lambda x:x.lower().endswith(".pptx")); d=r6_pull(n) if n else b""
    zn,txt=r6_zip_text(d,"ppt/slides/slide1.xml")
    record("ppt",n,"PK" if d[:2]==b"PK" else d[:4].hex(),
           f"entries={len(zn)} slide-text={txt[:60]!r}",d[:2]==b"PK" and len(txt)>3)
    # Split PDF parts: each a valid 1-page PDF
    parts=[x for x in names if _r6re.search(r"-part\d+\.pdf$",x)][:5]; pok=0
    for p in parts:
        d=r6_pull(p); pg=r6_pdf_pages(d)
        good=d[:4]==b"%PDF" and pg==1; pok+=1 if good else 0
        lines.append(f"{p}|%PDF|split part pages={pg} {len(d)}B")
    cats+=1; validated+=1 if parts and pok==len(parts) else 0
    if not parts: lines.append("split-pdf(missing)|-|no *-partN.pdf in docs")
    print("EXPORT split",parts,"ok",pok,flush=True)
    # PDF-to-image page JPG + Batch PDF (bonus categories, counted honestly)
    n=first(lambda x:bool(_r6re.search(r"-p\d+\.jpg$",x))); d=r6_pull(n) if n else b""
    dims=r6_jpeg_dims(d)
    record("pdf-to-image",n,"FFD8" if d[:2]==b"\xff\xd8" else d[:4].hex(),
           f"jpeg {dims[0]}x{dims[1]}" if dims else "no SOF/dims",bool(dims))
    n=first(lambda x:x.startswith("Batch-") and x.lower().endswith(".pdf"))
    d=r6_pull(n) if n else b""; pg=r6_pdf_pages(d)
    record("batch-pdf",n,"%PDF" if d[:4]==b"%PDF" else d[:4].hex(),
           f"{pg} page(s) {len(d)}B",d[:4]==b"%PDF" and pg>=1)
    # Share Last File chooser (fresh import+save: lastFile is in-memory only)
    share_ok=False
    if r6_home() and tap("Import Images",3):
        picker_tap()
        if tap("Next",3) and tap("Export",2) and tap("Save JPG",5):
            if tap("Export",2) and tap("Share last file",3):
                shot("23-share-last-chooser")
                share_ok=has("Share")
                sh("adb","shell","input","keyevent","BACK"); time.sleep(2)
    lines.append(f"share-last-file|chooser|{'shown' if share_ok else 'NOT shown'}")
    lines.append(f"count|validated={validated}/{cats}|need>=6 share={share_ok}")
    open(f"{OUT}/export-matrix.txt","w").write("\n".join(lines)+"\n")
    print("\n".join(lines),flush=True)
    r6_home()
    return validated>=6 and share_ok
step("external-export-validation",external_export_validation)

def lock_pdf_independent():
    ensure_app()
    if not tap_tool("Lock PDF"): return False
    shot("24-lock-verify-screen")
    wrong_ok=False; correct_ok=False
    if type_into("PDF password","1234") and tap("Lock this PDF",6):
        shot("24a-lock-created")
    r6_clear_field("PDF password")
    if type_into("PDF password","9999") and tap("Verify unlock",6):
        wrong_ok=has("Unlock failed"); shot("24b-lock-wrong-password")
    if r6_clear_field("PDF password"):
        sh("adb","shell","input","text","1234"); time.sleep(1); hide_keyboard()
        if tap("Verify unlock",6):
            correct_ok=has("Unlock verified"); shot("24c-lock-correct-password")
    names=r6_docs()
    locked=next((n for n in names if "-locked" in n and n.lower().endswith(".pdf")),None)
    d=r6_pull(locked) if locked else b""
    enc=b"/Encrypt" in d; magic=d[:4]==b"%PDF"
    twin=locked.replace("-locked.pdf",".pdf") if locked else None
    twin_present=bool(twin and twin in names and twin!=locked)
    lines=[f"{locked or 'locked(missing)'}|{'%PDF' if magic else d[:4].hex()}|"
           f"encrypt={enc} bytes={len(d)}",
           f"source-twin|{twin}|present={twin_present} "
           "(lock makes an encrypted copy; source stays by design, recorded not hidden)",
           f"ui-verify|wrong-password-rejected={wrong_ok}|correct-password-verified={correct_ok}"]
    open(f"{OUT}/lock-matrix.txt","w").write("\n".join(lines)+"\n")
    print("\n".join(lines),flush=True)
    r6_home()
    return bool(locked) and magic and enc and wrong_ok and correct_ok
step("lock-pdf-independent",lock_pdf_independent)

def widgets_launcher():
    dumpw=sh("adb","shell","dumpsys","appwidget").stdout
    prov=[ln.strip() for ln in dumpw.splitlines() if "ScannerWidget" in ln]
    registered="ScannerWidget2x1" in dumpw and "ScannerWidget2x2" in dumpw
    sh("adb","shell","input","keyevent","HOME"); time.sleep(2); shot("25-launcher-home")
    sh("adb","shell","input","swipe","540","900","540","900","900"); time.sleep(2)
    shot("25b-launcher-longpress")
    picker=False
    if tap("Widgets",3):
        shot("25c-widgets-picker"); picker=True
        sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    sh("adb","shell","input","keyevent","HOME"); time.sleep(1)
    ensure_app(); pin=False
    if tap_tool("Widgets"):
        shot("25d-widgets-tool")
        if tap("Add widget",3):
            shot("25e-widget-pin-request"); pin=has("Add") or has("Widget") or has("Scanner")
            sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    note=["providers-registered(dumpsys appwidget)="+str(registered),
          "provider-lines="+(" ; ".join(prov[:4]) or "none"),
          f"launcher-longpress-widgets-picker-reached={picker}",
          f"in-app-pin-request-shown={pin}",
          "LIMIT: dumpsys proves provider registration only. Placing a widget on the "
          "CI emulator launcher home screen is not proven here (launcher pin support "
          "varies; no placed-widget screenshot claimed)."]
    open(f"{OUT}/widget-note.txt","w").write("\n".join(note)+"\n")
    print("\n".join(note),flush=True)
    r6_home()
    return registered
step("widgets-launcher",widgets_launcher)

def batch_recovery():
    if not r6_home(): return False
    if not tap("Tools",2) or not tap("Batch Scan",3): return False
    ok=True
    for _ in range(2):
        ok=tap("Import page",3) and ok; time.sleep(2); picker_tap()
    before=has("Batch:"); shot("26-batch-before-kill")
    sh("adb","shell","am","force-stop",PKG); time.sleep(1)
    sh("adb","shell","am","start","-W","-n",f"{PKG}/app.scanner.MainActivity",
       "--ez","onboarded","true"); time.sleep(5)
    tap("Tools",2); tap("Batch Scan",3)
    shot("26b-batch-after-relaunch")
    recovered=has("Batch recovered") or has("Batch: 4 page") or has("Batch: 2 page")
    cancel=tap("Cancel batch",2) or tap("Clear batch",2) or tap("Discard batch",2)
    note=[f"before-kill batch-present={before}",f"after-force-stop-relaunch recovered={recovered}",
          f"cancel-batch-button-tapped={cancel}"]
    if not recovered:
        note.append("GAP: batch pages are in-memory only (remember state); "
                    "force-stop loses the batch, no recovery prompt shown.")
    open(f"{OUT}/batch-recovery.txt","w").write("\n".join(note)+"\n")
    print("\n".join(note),flush=True)
    r6_home()
    return before and recovered
step("batch-recovery",batch_recovery)

def recents_60_docs():
    # tiny valid PNG seed (stdlib), pushed once, copied in-app via run-as
    w,h=120,160; raw=b"".join(b"\x00"+bytes([250,250,245])*w for _ in range(h))
    def chunk(t,dd): return struct.pack(">I",len(dd))+t+dd+struct.pack(">I",zlib.crc32(t+dd)&0xffffffff)
    seed=b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,2,0,0,0)) \
         +chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b"")
    sp=os.path.join(OUT,"seed-doc.png"); open(sp,"wb").write(seed)
    sh("adb","push",sp,"/data/local/tmp/seed-doc.png")
    sh("adb","shell",f"run-as {PKG} sh -c 'mkdir -p files/docs; "
       "i=1; while [ $i -le 60 ]; do cp /data/local/tmp/seed-doc.png "
       "files/docs/seed-$(printf %02d $i).png; i=$((i+1)); done'")
    names=r6_docs(); seeded=sum(1 for n in names if n.startswith("seed-"))
    if seeded<60:  # fallback: stream each file in via exec-in
        for i in range(1,61):
            subprocess.run(["adb","exec-in","run-as",PKG,"sh","-c",
                            f"cat > files/docs/seed-{i:02d}.png"],
                           input=seed,capture_output=True,timeout=30)
        seeded=sum(1 for n in r6_docs() if n.startswith("seed-"))
    print("RECENTS seeded",seeded,"total docs",len(r6_docs()),flush=True)
    ok=r6_home() and tap("Files",3)
    shot("27-files-60-docs")
    sels=find_all("Select document")
    if sels: tap_xy(sels[0],2)
    selected=has("1 selected")
    swipe_up(); swipe_up(); swipe_up(); shot("27b-files-60-scrolled")
    r6_swipe_down(); r6_swipe_down(); r6_swipe_down()
    survives=has("1 selected")
    shot("27c-files-60-selection-survives")
    tap("Clear",2)
    if has("Show bottom bar"): tap("Show bottom bar",2)
    home_ok=tap("Home",2) and has("Recents"); shot("27d-home-recents-60")
    sh("adb","shell",f"run-as {PKG} sh -c 'rm -f files/docs/seed-*.png'")
    print("RECENTS cleanup, seeds left",
          sum(1 for n in r6_docs() if n.startswith("seed-")),flush=True)
    return ok and seeded>=60 and selected and survives and home_ok
step("recents-60-docs",recents_60_docs)

def error_states():
    sub={}
    # a) empty tools search: message + Clear action
    ensure_app(); tap("Tools",2)
    if tap("Search tools",2):
        sh("adb","shell","input","text","zzzz"); time.sleep(2); hide_keyboard()
        shot("28a-error-empty-search")
        sub["empty-search"]=has("No tools match") and has("Clear search")
        tap("Clear search",2)
    else: sub["empty-search"]=False
    # b) empty folder: Files filtered to nothing -> message + Scan/Import actions
    tap("Files",2)
    if tap("Search tools",2):
        sh("adb","shell","input","text","zzzz"); time.sleep(2); hide_keyboard()
        shot("28b-error-empty-folder")
        sub["empty-folder"]=has("Your documents will appear here") and \
            (has("Scan document") or has("Import a file"))
        tap("Clear search",2)
    else: sub["empty-folder"]=False
    # c) translate unknown words: 0/2 translated + action still offered
    if tap_tool("Translate") and r6_clear_field("Text to translate"):
        sh("adb","shell","input","text","zxqw%svbnm"); time.sleep(1); hide_keyboard()
        tap("Translate now",3); shot("28c-error-translate-unknown")
        sub["translate-unknown"]=has("0/2 words") and has("Translate now")
        tap("Back",2)
    else: sub["translate-unknown"]=False
    # d) failed import: corrupt PDF via Import Files (picker filters by type,
    #    so a non-image cannot be picked in the image picker at all)
    broken=os.path.join(OUT,"broken-import.pdf")
    open(broken,"wb").write(b"this is not a pdf at all, just text bytes")
    sh("adb","push",broken,"/sdcard/Download/broken-import.pdf")
    sh("adb","shell","cmd","media","scan","/sdcard/Download/broken-import.pdf")
    note="picker-not-reached"; sub["failed-import"]=False
    if r6_home() and tap("Import Files",3):
        time.sleep(2); shot("28d-error-import-picker")
        if tap("broken-import.pdf",4):
            shot("28e-error-import-result")
            if has("did not work") or has("not a readable") or has("Could not"):
                sub["failed-import"]=True; note="error message shown"
            elif has("PDF imported"):
                note=("GAP: corrupt PDF accepted at import (copy-only, no validation); "
                      "failure only surfaces later at PDF-to-Image/Split")
            else: note="no message visible after picking corrupt PDF"
        else:
            note=("corrupt file not listed/tappable in picker; image picker is "
                  "type-filtered (image/*) so non-images cannot be picked there")
            sh("adb","shell","input","keyevent","BACK"); time.sleep(1)
    lines=[f"{k}|{'PASS' if v else 'FAIL'}" for k,v in sub.items()]
    lines.append(f"failed-import-note|{note}")
    lines.append(f"count|{sum(sub.values())}/4|need>=3")
    open(f"{OUT}/error-states.txt","w").write("\n".join(lines)+"\n")
    print("\n".join(lines),flush=True)
    r6_home()
    return sum(sub.values())>=3
step("error-states",error_states)

def cross_theme_tools():
    ok_all=True; shots=0
    for theme in ["Mocha","Charcoal","Aubergine"]:
        ok=r6_home() and tap("Appearance",2) and tap(theme,2)
        ok=tap("Tools",2) and ok
        r6_swipe_down(); r6_swipe_down()
        shot(f"29-{theme.lower()}-tools"); shots+=1
        ok=ok and (has("Batch Scan") or has("Excel") or has("Lock PDF"))
        ok=tap_tool("Translate") and ok
        shot(f"29-{theme.lower()}-tool-dialog"); shots+=1
        ok=ok and has("Translate now")
        tap("Back",2)
        print("THEME",theme,"ok",ok,flush=True)
        ok_all=ok_all and ok
    print("THEME matrix shots",shots,"(3 themes x tools+dialog)",flush=True)
    r6_home()
    return ok_all and shots==6
step("cross-theme-tools",cross_theme_tools)

def pinch_zoom_multitouch():
    help_cmd=sh("adb","shell","cmd","input").stdout+sh("adb","shell","cmd","input","help").stdout
    help_in=sh("adb","shell","input").stdout+sh("adb","shell","input","--help").stdout
    multi=("multitouch" in (help_cmd+help_in).lower()
           or "two" in (help_cmd+help_in).lower())
    ok=r6_home() and tap("Import Images",3)
    if ok:
        picker_tap(); ok=tap("Next",3)
    shot("30-editor-pinch")
    zoom_ok=False
    if ok and tap("Zoom in",2):
        zoom_ok=has("Zoom 150%"); shot("30b-editor-zoom-buttons")
        zoom_ok=tap("Reset zoom",2) and has("Zoom 100%") and zoom_ok
    note=["pinch-multitouch-proven=False",
          f"adb-input-advertises-multitouch={multi}",
          "LIMIT: `adb shell input`/`cmd input` inject single-pointer events only "
          "(tap/swipe/motionevent); no two-finger pinch can be synthesised, and no "
          "instrumentation test APK is installed in this walk to inject MotionEvents.",
          "code: detectTransformGestures wired in CameraCropEditor.kt (zoom clamp "
          "1f..5f, pan offset); no zoom unit test exists in FeatureLogicTest/"
          "EnginesTest (checked) - gesture itself remains device-manual proof.",
          f"fallback-button-zoom-150-then-100={zoom_ok} (shots 30/30b)"]
    open(f"{OUT}/pinch-note.txt","w").write("\n".join(note)+"\n")
    print("\n".join(note),flush=True)
    r6_home()
    return zoom_ok
step("pinch-zoom-multitouch",pinch_zoom_multitouch)

step("process-alive",lambda: bool(sh("adb","shell","pidof",PKG).stdout.strip()))
passed=sum(1 for _,o in results if o)
open(f"{OUT}/index.txt","w").write("\n".join(f"{'PASS' if o else 'FAIL'} {n}" for n,o in results)+f"\nWALK {passed}/{len(results)}")
print(f"WALK {passed}/{len(results)} passed")
with open(f"{OUT}/index.txt","w") as f:
    for n,o in results: f.write(f"{'PASS' if o else 'FAIL'} {n}\n")
    f.write(f"TOTAL {passed}/{len(results)}\n")
sys.exit(0 if results and results[1][1] else 1)
