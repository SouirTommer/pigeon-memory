#!/usr/bin/env bash
# Emulator smoke test: install APK, launch app, verify screenshot watch posts
# the pending notification, and fail on any fatal crash in logcat.
# NOTE: android-emulator-runner executes its `script:` input line-by-line in
# separate shells, so all multi-line logic must live in this file.
set -e

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.tommer.pigeonmemory/.MainActivity
sleep 5
APP_ALIVE=0
for i in 1 2 3 4 5 6; do
  if adb shell pidof com.tommer.pigeonmemory > /dev/null; then APP_ALIVE=1; break; fi
  sleep 2
done
if [ "$APP_ALIVE" != "1" ]; then
  adb logcat -d > fail_logcat.txt || true
  grep -i -A 10 "FATAL EXCEPTION\|AndroidRuntime\|pigeonmemory" fail_logcat.txt | head -60 || true
  echo "App died after launch"
  exit 1
fi
adb shell pm grant com.tommer.pigeonmemory android.permission.READ_MEDIA_IMAGES
adb shell pm grant com.tommer.pigeonmemory android.permission.POST_NOTIFICATIONS
adb shell am start -n com.tommer.pigeonmemory/.MainActivity -a com.tommer.pigeonmemory.START_WATCH
sleep 5
APP_ALIVE=0
for i in 1 2 3 4 5 6; do
  if adb shell pidof com.tommer.pigeonmemory > /dev/null; then APP_ALIVE=1; break; fi
  sleep 2
done
if [ "$APP_ALIVE" != "1" ]; then
  adb logcat -d > fail_logcat.txt || true
  grep -i -A 10 "FATAL EXCEPTION\|AndroidRuntime\|pigeonmemory" fail_logcat.txt | head -60 || true
  echo "App died after starting watch service"
  exit 1
fi

printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==' | base64 -d > /tmp/test_shot.png
adb shell mkdir -p /sdcard/Pictures/Screenshots
adb push /tmp/test_shot.png /sdcard/Pictures/Screenshots/test_shot.png
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/Screenshots/test_shot.png || true

MEDIA_STORE_OK=0
for i in $(seq 1 30); do
  sleep 1
  adb shell content query --uri content://media/external/images/media --projection _id --projection relative_path > media_store.txt || true
  if grep -q "Screenshots" media_store.txt; then MEDIA_STORE_OK=1; break; fi
done
if [ "$MEDIA_STORE_OK" != "1" ]; then
  adb logcat -d > fail_logcat.txt || true
  grep -i -A 10 "FATAL EXCEPTION\|AndroidRuntime\|pigeonmemory" fail_logcat.txt | head -60 || true
  echo "Test image never appeared in MediaStore"
  exit 1
fi

WATCH_OK=0
for i in $(seq 1 30); do
  sleep 1
  # JobScheduler content triggers can lag on the emulator; re-trigger an
  # immediate check via START_WATCH so the test does not depend on them.
  adb shell am start -n com.tommer.pigeonmemory/.MainActivity -a com.tommer.pigeonmemory.START_WATCH > /dev/null
  adb shell dumpsys notification --noredact > notif.txt
  if grep -q "已擷取" notif.txt; then WATCH_OK=1; break; fi
done
if [ "$WATCH_OK" != "1" ]; then
  adb logcat -d > fail_logcat.txt || true
  grep -i -A 10 "FATAL EXCEPTION\|AndroidRuntime\|pigeonmemory" fail_logcat.txt | head -60 || true
  echo "Screenshot watch did not post pending notification"
  grep -i pigeon notif.txt | head -20
  adb shell dumpsys jobscheduler | grep -A 5 pigeonmemory || true
  exit 1
fi
echo "Screenshot watch OK: pending notification posted"

adb logcat -d > logcat.txt
if grep -q "FATAL EXCEPTION" logcat.txt; then
  echo "Crash found:"
  grep -A 15 "FATAL EXCEPTION" logcat.txt
  exit 1
fi
echo "Smoke test passed: app alive, no fatal crashes"
