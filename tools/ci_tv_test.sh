#!/bin/bash
# Android TV emülatörü: TvTest (kumanda), sonuçları topla.
set -x
mkdir -p out
adb wait-for-device
gradle :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mhmmtbg.x5reframe.TvTest --no-daemon --stacktrace > out/test.log 2>&1
code=$?
adb logcat -d -s TestRunner:* AndroidRuntime:E > out/logcat.txt || true
adb pull /sdcard/Download/x5test out/files || true
exit $code
