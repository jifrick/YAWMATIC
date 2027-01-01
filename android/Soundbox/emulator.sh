#!/bin/bash
set -eu
adb install -r app/build/outputs/apk/pilot/app-pilot.apk
adb install -r app/build/outputs/apk/androidTest/pilot/app-pilot-androidTest.apk
pkg=online.yawmatic.soundbox
adb shell cmd notification allow_listener "$pkg/$pkg.PaymentListener"
adb shell am start -W -n "$pkg/.MainActivity"
sleep 4
adb shell uiautomator dump /sdcard/soundbox.xml
adb shell cat /sdcard/soundbox.xml | grep -o 'text="[^"]*"' | head -50 || true
adb shell am instrument -w "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee instrument.log
grep -F 'OK (4 tests)' instrument.log
adb shell cmd notification disallow_listener "$pkg/$pkg.PaymentListener"
