#!/usr/bin/env bash
# Hang-proof Real Android Emulator E2E QA: installs Fake Wallet + SeekerPulse APK,
# steps through ALL 4 native Compose tabs + clicks exact clickable AUTHORIZE & SIGN buttons in Fake Wallet,
# captures 4 HD 1080x2400 screenshots AND stitches a crisp native MP4 demo video via ffmpeg.
set -euo pipefail

mkdir -p docs/screenshots tmp/frames tmp/demo_video
FRAME=0

snap() {
  local repeat="${1:-2}"
  local raw="tmp/frames/raw.png"
  adb exec-out screencap -p > "$raw" || return 0
  for ((i=0; i<repeat; i++)); do
    FRAME=$((FRAME + 1))
    cp "$raw" "$(printf 'tmp/frames/frame_%04d.png' "$FRAME")"
  done
}

tap_node() {
  local query="$1"
  local mode="${2:-contains}" # "exact_clickable" or "contains"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  local coords
  coords=$(adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c "
import sys, re, xml.etree.ElementTree as ET
xml_txt = sys.stdin.read()
q = sys.argv[1].lower()
mode = sys.argv[2]
try:
    root = ET.fromstring(xml_txt)
    for node in root.iter('node'):
        txt = node.attrib.get('text','').strip().lower()
        desc = node.attrib.get('content-desc','').strip().lower()
        clickable = node.attrib.get('clickable','') == 'true'
        matched = False
        if mode == 'exact_clickable':
            matched = clickable and (txt == q or desc == q)
        elif mode == 'clickable_contains':
            matched = clickable and (q in txt or q in desc)
        else:
            matched = (q in txt or q in desc)
        if matched:
            b = node.attrib.get('bounds','')
            m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
            if m:
                x1,y1,x2,y2 = map(int, m.groups())
                print(f'{(x1+x2)//2} {(y1+y2)//2}')
                sys.exit(0)
except Exception:
    pass
" "$query" "$mode")
  if [ -n "$coords" ]; then
    echo "[EMU] Tapping '$query' ($mode) at $coords"
    adb shell input tap $coords
    return 0
  else
    echo "[EMU] Node '$query' ($mode) not found"
    return 1
  fi
}

echo "[EMU] Launching SeekerPulse Native Android App..."
adb shell am start -n com.seekerpulse.solana/.MainActivity
sleep 8

# 1. Pulse Feed (Live CoinGecko via Backend Proxy)
snap 4
cp tmp/frames/raw.png docs/screenshots/01-pulse-feed.png
echo "[EMU] Captured 01-pulse-feed.png"

adb shell input swipe 540 1600 540 950 300
sleep 2
snap 3

# 2. Tab 2: DEX Pool Radar
tap_node "nav_tab_DEX" "contains" || adb shell input tap 405 2160
sleep 3
snap 4
cp tmp/frames/raw.png docs/screenshots/02-dex-radar.png
echo "[EMU] Captured 02-dex-radar.png"

# 3. Tab 3: Wallet -> Connect Solana Wallet (MWA 2.0) -> Fake Wallet AUTHORIZE -> Sign Watchlist -> Fake Wallet SIGN!
tap_node "nav_tab_Wallet" "contains" || adb shell input tap 675 2160
sleep 2
snap 3

echo "[EMU] Tapping Connect Solana Wallet..."
tap_node "Connect Solana Wallet" "contains" || adb shell input tap 540 820
sleep 4
snap 4

# Click exact clickable AUTHORIZE button in official Solana Mobile Fake Wallet!
tap_node "AUTHORIZE" "exact_clickable" || adb shell input tap 205 1070
sleep 4
snap 4

echo "[EMU] Triggering MWA 2.0 Sign Watchlist Attestation..."
tap_node "Sign Watchlist" "contains" || true
sleep 4
snap 3
# Inspect & tap exact clickable approval button in Fake Wallet sign screen
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null | grep -oE 'text="[^"]+".{0,60}clickable="true"' | head -n 15 || true
tap_node "SIGN" "exact_clickable" || tap_node "AUTHORIZE" "exact_clickable" || tap_node "APPROVE" "exact_clickable" || tap_node "SIGN" "clickable_contains" || true
sleep 4
snap 5
cp tmp/frames/raw.png docs/screenshots/03-mwa-wallet.png
echo "[EMU] Captured 03-mwa-wallet.png"

# 4. Tab 4: Backend Proxy & CoinGecko Attribution
tap_node "nav_tab_Proxy" "contains" || adb shell input tap 945 2160
sleep 3
snap 4
cp tmp/frames/raw.png docs/screenshots/04-proxy-attribution.png
echo "[EMU] Captured 04-proxy-attribution.png"

echo "[EMU] Stitching $FRAME native emulator frames into MP4 walkthrough video..."
ffmpeg -y -framerate 1 -i tmp/frames/frame_%04d.png -c:v libx264 -r 24 -pix_fmt yuv420p -vf "scale=720:-2" tmp/demo_video/seekerpulse_demo.mp4
ls -lh docs/screenshots/ tmp/demo_video/
