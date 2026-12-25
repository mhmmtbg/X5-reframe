#!/bin/bash
# Emülatörde uçtan uca test: örnek klibi yükle, testleri çalıştır, sonuçları topla.
set -x
adb wait-for-device
adb push media/clip.insv /data/local/tmp/clip.insv
adb push media/clip.lrv /data/local/tmp/clip.lrv
adb shell chmod 644 /data/local/tmp/clip.insv /data/local/tmp/clip.lrv
gradle :app:connectedDebugAndroidTest --no-daemon --stacktrace > out/test.log 2>&1
echo "exit=$?" >> out/test.log
adb logcat -d -s ExportTest:* PlaybackTest:* StitchTest:* ScreenshotTest:* FlatMediaTest:* PerfTest:* OscClientTest:* CameraLister:* ImageFrameSource:* FeatureTour:* X5Player:* TrackDecoder:* MediaCodec:E CCodec:E AndroidRuntime:E > out/logcat.txt || true
latest=$(adb shell ls -t /sdcard/Movies/X5Reframe/ 2>/dev/null | head -1 | tr -d '\r')
[ -n "$latest" ] && adb pull "/sdcard/Movies/X5Reframe/$latest" out/export.mp4 || true
adb pull /sdcard/Download/x5test out/files || true
find out/files -name "*.mp4" -delete 2>/dev/null || true

# Yayın paketi (R8 ile küçültülmüş) gerçekten çalışıyor mu: ana ekran, 360 düzenleyici ve yüz algılamalı oto düzenleme
smoke() {
  adb root; sleep 5; adb wait-for-device
  adb uninstall com.mhmmtbg.x5reframe; adb install app/build/outputs/apk/release/app-x86_64-release.apk || return 1
  adb logcat -c
  P=com.mhmmtbg.x5reframe
  adb shell am start -W -n $P/.MainActivity; sleep 6; adb exec-out screencap -p > out/release_home.png
  adb shell am start -W -n $P/.EditorActivity -d file:///data/local/tmp/clip.insv --es lrv file:///data/local/tmp/clip.lrv --ez auto true
  sleep 15; adb exec-out screencap -p > out/release_auto.png
  sleep 60; adb exec-out screencap -p > out/release_editor.png
  adb logcat -d > out/release_logcat_full.txt
  grep -E "FATAL EXCEPTION|ClassNotFound|NoSuchMethod|NoClassDef|UnsatisfiedLink" -A 12 out/release_logcat_full.txt > out/release_errors.txt
  rm out/release_logcat_full.txt
  adb shell pidof $P && ! grep -q "FATAL EXCEPTION" out/release_errors.txt
}
if smoke; then echo "yayın paketi: çalışıyor" > out/release_smoke.txt; else echo "yayın paketi: HATA" > out/release_smoke.txt; fi
