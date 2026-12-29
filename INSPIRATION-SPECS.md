# Human-made scanner UI inspiration — real screenshots only
Date: 29 Dec 2026. Sir order: human-made, NOT AI-generated; layout same-to-same as CamScanner; other apps secondary clean patterns only.
No AI/mockup images in this folder. Clean-room: layout patterns/order only, no assets/icons/branding copied.

## PRIMARY: CamScanner exact layout (real emulator captures, v7.31.5, 1080x2400)
Source: our GitHub KVM emulator walk, com.intsig.camscanner, 90 screenshots / 18 windows in ~/workspace/camscanner-screenshots/evidence/. Best set copied to camscanner-exact/:
- home.png (=005) — Home exact order
- tools.png (=070) — Tools exact order
- files.png (=069) — Files exact order
- camera.png (=041) — Capture exact order
- onboarding.png (=001), me-settings.png (=079)
Store promo (secondary, older/dark variant, do NOT use for order): camscanner-store-1/2/3.png (play-lh.googleusercontent.com = Google Play CDN)

### CamScanner exact order — rebuild same-to-same
HOME top→bottom:
1. Search pill (full-width minus right icons, radius ~12dp, height ~48dp, magnifier + "Search") + small icons right
2. (CamScanner: promo banner — AVOID, replace with nothing/appearance small box row)
3. Quick tools grid 4 columns x 2 rows, circle icon ~44dp + label 13sp below, order: Smart Scan | PDF Tools | Import Images | Import Files / ID Cards | Extract Text | Solver AI(REMOVE→All Tools or QR) | All
4. White sheet section radius top ~16dp: "Recents" 20sp bold left, "View All >" grey right
5. Empty state: centred doc illustration, "No Recent File" grey 16sp, outline pill button "Scan new docs" (radius 8-10dp, height ~44dp, accent border/text) — or recent doc list rows
6. Camera FAB bottom-right, circle ~56dp, accent fill, white camera icon 28dp, margin 16dp, above bottom nav
7. Bottom nav 4 items: Home | Files | Tools | Me, icon 24dp + label 12sp, active accent, inactive grey, height ~56dp + gesture inset, hairline top divider. NO centre FAB in nav (FAB floats bottom-right).

TOOLS top→bottom:
1. "Tools" 28sp bold left + search icon right (48dp target)
2. (promo card — AVOID)
3. White sheet, sections in order with 16sp bold headers: Scan / Import / Convert (+ PDF Tools section in full app)
   - Scan 4-col grid order: ID Cards, Extract Text, ID Photo Maker, Formula, photo translation, Book, Receipt, Slides, Whiteboard, Timestamp
   - Import: Import Images, Import Files
   - Convert: To Word, To Excel, To PPT, PDF to Images, PDF to Long Image
4. Tool cell: soft pastel circle ~48dp, glyph ~24dp centred, label 12-13sp below (max 2 lines), cell height ~84dp, equal columns, row gap ~16dp
5. Bottom nav same, Tools active. No FAB on Tools.

FILES top→bottom:
1. Left small chip/avatar + label, right Search pill (~half width, radius 12dp, height ~40dp)
2. Three white cards row (radius ~14dp, height ~92dp, gap 10dp): Import Files | Import Images | Create Folder — icon 32dp top, label 14sp below
3. "All (0) v" 18sp bold left; right icon row sort / grid-list / select (24dp icons, 48dp targets)
4. Folder row card (radius ~10dp, height ~72dp): folder icon 40dp left, name 16sp
5. Camera FAB bottom-right 56dp; bottom nav Files active.

CAMERA:
1. Black top bar: X left, flash / HD / overflow right (24dp icons, 48dp targets)
2. Full-bleed viewfinder, detected quad outline accent
3. Mode strip horizontal scroll above shutter, centred active mode accent 15sp, inactive white/grey: ...Extract Text | To Word | Sign | Single(active) | Batch | Smart Erase...
4. Bottom black bar: All Features (grid icon+12sp label) left | shutter centre circle ~72dp white fill + accent ring 4dp | Import Images | Import Files right (icon 24dp + 11sp label)

ONBOARDING: 1 welcome screen (headline, Next pill button) → paywall (AVOID) → coach overlay "HD scan Start here" → Home. Ours: 1 screen, Get started + Skip, zero permission asks, ≤2 taps to shutter.

## SECONDARY: other human apps (real store/official/human captures)
| App | File | Source (labelled) | Clean pattern to take | Avoid |
|---|---|---|---|---|
| Adobe Scan | adobe-scan-1/2/3.png | Google Play CDN play-lh | Edit screen: doc centre, filter thumbnail strip above bottom tool row (Crop/Rotate/Edit text/Filters/Adjust/Cleanup, icon+11sp), selected tool filled rounded tile radius ~10dp, bottom "Keep scanning" text + pill "Save PDF" accent right | German/store promo framing, paywall |
| Genius Scan | genius-scan-official.png | Official thegrizzlylabs.com | Documents list: 28sp bold title, search pill radius ~10dp, filter chip pill, list rows thumb+title16+meta12+tag pills, orange + FAB bottom-left 56dp | — |
| Genius Scan | genius-scan-1.png | Google Play CDN | store variant | promo |
| SwiftScan | swiftscan-1/2.png | Google Play CDN | Search pill fully rounded in coloured header, section labels PINNED/TODAY 11sp caps grey, list rows thumb+title+meta, Cancel text right | red promo bg |
| Microsoft Lens | microsoft-lens-1.jpg | Human press capture of Play promo (winbuzzer) — Lens retired Feb-Mar 2026 | Capture: mode labels bottom WHITEBOARD/DOCUMENT/BUSINESS CARD caps 12sp, shutter white circle accent ring ~64dp, gallery icon left; confirm screen check FAB accent circle | retired app, promo panels |
| Google Drive scan | google-drive-scan-1.jpg | Human device screenshots (techwiser tutorial) | Bottom nav 4 (Home/Starred/Shared/Files) icon+label, + FAB rounded-square ~56dp radius 16dp bottom-right, create sheet: 3-col circle icons 48dp + label (Folder/Upload/Scan...) radius sheet top 24dp | arrows/blur in tutorial image |
| Apple Notes scan | apple-notes-scan-1.png | Human iPhone screenshots (appsverse tutorial) | Capture minimal: Cancel left, flash/Auto right text 15sp, shutter white circle ~64dp centre bottom, yellow quad overlay; action sheet rows centred text, radius ~14dp | tutorial arrows/circles |

Designer lane (separate): designers/INDEX.md — Behance Vadym Talan etc., polish only, CamScanner order wins.

## Exact specs for LV rebuild (apply in ~/workspace/camscanner-apk/proj/)
- Screen margin 16dp; 8pt spacing (8/16/24/32); section gap 24dp; grid gap 12-16dp
- Bottom nav: 4 items Home/Files/Tools/Me, 56dp + inset, icon 24dp, label 12sp, active = theme accent, hairline divider. Camera FAB 56dp circle bottom-right 16dp margin, 16dp above nav (Home/Files only)
- Quick/tools grid: 4 columns equal; circle 44-48dp; glyph 24dp; label 12-13sp, 1-2 lines centred; cell ≥76dp tall, target ≥48dp
- Buttons: primary pill/rounded radius 14dp min (fully rounded for Save/Done), height 48-52dp, label 15-16sp semibold centred; outline button radius 10dp height 44dp. NEVER merge/overlap neighbours: min 12dp gap, Done separate from theme name
- Appearance/theme: SMALL box only — one row/card radius 12dp, height ~56dp: "Appearance" label left + 3 swatch circles 28dp right (Carbon+Lime/Charcoal+Amber/Cabernet), selected ring 2dp accent. Never big theme buttons, never on Home hero; put in Me/Settings + small entry on Home if needed
- Cards radius 14-16dp; search pill radius 12dp height 44-48dp; sheet top radius 16-24dp; chips pill radius 999, height 32dp
- Type: one clean bold family (Sora headings/Manrope body already locked): screen title 28sp bold, section 16-20sp bold, body 14-15sp, label 12-13sp, meta 12sp grey
- Colour: our 3 dark themes, ONE accent per theme, soft muted tool-circle tints; CamScanner teal/white NOT copied (layout same, skin ours)
- Capture: black bars, mode strip centred active, shutter 72dp white + accent ring, side actions icon+label
- Edit/filter: doc centre, filter thumbnails strip, bottom tool row icon+label, selected filled tile, Keep scanning + Save pill
- Onboarding: 1 screen, headline + Get started pill + Skip text, no paywall/login/permission wall
- Avoid: promo banners, paywall, crown/EDU badges, Solver AI/AI chat/CountCam (removed), tiny <48dp targets, gradient/glow soup, big appearance buttons, overlapping labels
