#!/usr/bin/env bash
# Installs the app on the emulator, then checks the read-aloud switch, Test voice and alarms.
set -u
APK="$1"; PKG=mu.myt.helpdeskroster
mkdir -p out
adb wait-for-device
adb install -r "$APK" | tee out/install.txt
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell media volume --stream 5 --set 7 >/dev/null 2>&1 || true
{
  echo "default engine: $(adb shell settings get secure tts_default_synth)"
  echo "engines:"; adb shell cmd package query-services -a android.intent.action.TTS_SERVICE | grep -i packageName || echo "  none listed"
} > out/tts-engines.txt
cat out/tts-engines.txt
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity
sleep 8
node .github/emulator/phone-test.js || echo "phone-test.js exited with $?" >> out/results.txt
adb exec-out screencap -p > out/screen-end.png
adb logcat -d -s HelpdeskRoster:V TextToSpeech:V AndroidRuntime:E > out/logcat.txt
adb shell dumpsys alarm | grep -A2 "$PKG" | head -60 > out/alarms.txt
adb shell dumpsys notification --noredact | grep -B2 -A12 "pkg=$PKG" | head -80 > out/notifications.txt
adb shell run-as $PKG cat shared_prefs/voice.xml > out/voice-prefs.xml 2>&1
echo "== results"; cat out/results.txt; echo "== logcat"; cat out/logcat.txt
echo "== voice prefs"; cat out/voice-prefs.xml
echo "== alarms (first lines)"; head -20 out/alarms.txt
echo "== notifications"; grep -E "pkg=|android.title|android.text" out/notifications.txt | head -20
if grep -q "FATAL EXCEPTION" out/logcat.txt; then echo "app crashed"; exit 1; fi
