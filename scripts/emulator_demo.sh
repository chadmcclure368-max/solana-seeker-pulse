#!/usr/bin/env bash
# Hang-proof Real Android Emulator E2E QA: installs Fake Wallet + SeekerPulse APK,
# steps through all 4 native Jetpack Compose tabs + real MWA 2.0 Authorize & Sign Attestation,
# captures 4 HD screenshots (docs/screenshots/) AND stitches a crisp native MP4 demo video via ffmpeg.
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

tap_text() {
  local query="$1"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  local coords
  coords=$(adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c "
import sys, re, xml.etree.ElementTree as ET
xml_txt = sys.stdin.read()
q = sys.argv[1].lower()
try:
    root = ET.fromstring(xml_txt)
    for node in root.iter('node'):
        t = (node.attrib.get('text','') + ' ' + node.attrib.get('content-desc','')).lower()
        if q in t:
            b = node.attrib.get('bounds','')
            m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
            if m:
                x1,y1,x2,y2 = map(int, m.groups())
                print(f'{(x1+x2)//2} {(y1+y2)//2}')
                sys.exit(0)
except Exception:
    pass
" "$query")
  if [ -n "$coords" ]; then
    echo "[EMU] Tapping '$query' at $coords"
    adb shell input tap $coords
    return 0
  else
    echo "[EMU] Node '$query' not found"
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

# Scroll Pulse Feed gently
adb shell input swipe 540 1600 540 900 300
sleep 2
snap 3

# Tap Breakout filter chip
tap_text "+5%" || true
sleep 2
snap 3
tap_text "All" || true
sleep 1

# 2. DEX Pool Radar
tap_text "DEX" || adb shell input tap 405 2280
sleep 3
snap 4
cp tmp/frames/raw.png docs/screenshots/02-dex-radar.png
echo "[EMU] Captured 02-dex-radar.png"

adb shell input swipe 540 1600 540 950 300
sleep 2
snap 3

# 3. Wallet MWA 2.0 Connect + Sign Attestation via official Solana Mobile Fake Wallet
tap_text "Wallet" || adb shell input tap 675 2280
sleep 2
snap 3

tap_text "Connect Solana Wallet" || true
sleep 4
snap 3
# Approve inside official Solana Mobile Fake Wallet!
tap_text "Authorize" || tap_text "Approve" || tap_text "Allow" || true
sleep 4
snap 3

# Sign Ed25519 Watchlist Attestation via MWA 2.0!
tap_text "Sign Watchlist" || true
sleep 4
snap 3
tap_text "Sign" || tap_text "Approve" || tap_text "Authorize" || true
sleep 4
snap 5
cp tmp/frames/raw.png docs/screenshots/03-mwa-wallet.png
echo "[EMU] Captured 03-mwa-wallet.png"

# 4. Backend Proxy & CoinGecko Attribution
tap_text "Proxy" || adb shell input tap 945 2280
sleep 3
snap 4
cp tmp/frames/raw.png docs/screenshots/04-proxy-attribution.png
echo "[EMU] Captured 04-proxy-attribution.png"

echo "[EMU] Stitching $FRAME native emulator frames into MP4 walkthrough video..."
ffmpeg -y -framerate 1 -i tmp/frames/frame_%04d.png -c:v libx264 -r 24 -pix_fmt yuv420p -vf "scale=720:-2" tmp/demo_video/seekerpulse_demo.mp4
ls -lh docs/screenshots/ tmp/demo_video/
