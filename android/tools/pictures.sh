#!/usr/bin/env bash
# Screen tests with pictures on an Android 13 emulator the size of Martin's narrower phone (1080x2408 at 480 dpi: 360 dp
# wide) with its text size of 1.15; then a short tour in other languages and with very large text. Run from android/ by android.yml ("pictures"). Pictures go to pictures/ and to the log
# as base64 in pieces (PICTURE name piece), because a cloud session can read a run's log but not its artifacts.
set -euo pipefail
command -v convert > /dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq imagemagick > /dev/null; }
SDK="${ANDROID_HOME:-$HOME/android-sdk}"
IMG="system-images;android-33;google_apis;x86_64"
# avdmanager and the emulator can disagree on where devices are kept; name the place for both.
export ANDROID_AVD_HOME="$HOME/.android/avd"; mkdir -p "$ANDROID_AVD_HOME"
export PATH="$SDK/platform-tools:$SDK/emulator:$SDK/cmdline-tools/latest/bin:$PATH"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
# The emulator refuses to start on a nearly full disk: on GitHub's throwaway machine, drop tools this build never uses.
[ "${GITHUB_ACTIONS:-}" = true ] && sudo rm -rf /usr/share/dotnet /opt/ghc /usr/share/swift "$SDK"/ndk
df -h / | tail -1
( ./gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest > gradle.log 2>&1 ) & BUILD=$!
sdkmanager "platform-tools" "emulator" "$IMG" > /dev/null
echo no | avdmanager create avd -n doogee -k "$IMG" --force > /dev/null
sed -i '/^disk.dataPartition.size/d' "$ANDROID_AVD_HOME/doogee.avd/config.ini"
sed -i '/^hw.lcd\./d; /^skin\./d; /^showDeviceFrame/d' "$ANDROID_AVD_HOME/doogee.avd/config.ini"
printf '%s\n' disk.dataPartition.size=2G hw.lcd.width=1080 hw.lcd.height=2408 hw.lcd.density=480 skin.name=1080x2408 skin.path=1080x2408 \
  >> "$ANDROID_AVD_HOME/doogee.avd/config.ini"
emulator -avd doogee -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect -memory 3072 > emulator.log 2>&1 & EMU=$!
wait $BUILD || { grep -E '^e: |FAILED|error' gradle.log; tail -40 gradle.log; exit 1; }
booted=
for _ in $(seq 1 100); do
  kill -0 $EMU 2>/dev/null || { echo "The emulator stopped:"; tail -40 emulator.log; exit 1; }
  [ "$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { booted=1; break; }
  sleep 3
done
[ -n "$booted" ] || { echo "The emulator did not start in time:"; adb devices; tail -40 emulator.log; exit 1; }
adb shell wm size; adb shell wm density
adb shell settings put global hide_error_dialogs 1   # a slow emulator puts "isn't responding" boxes over the app
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done
adb shell 'mkdir -p /data/local/tmp/pictures; input keyevent 82'
adb shell settings put system font_scale "1.15"
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
APP=uk.newbroman.phrasemaster.debug
if git log -1 --format=%B | grep -q '\[film\]'; then   # only the screens for the Google Play video, sharper, with the taps
  adb shell settings put global sysui_demo_allowed 1
  demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
  demo enter; demo clock -e hhmm 1000; demo battery -e level 100 -e plugged false; demo notifications -e visible false
  demo network -e wifi show -e level 4 -e fully true; demo network -e mobile hide
  adb shell settings put system font_scale 1.0
  adb shell am instrument -w -e film yes -e class uk.newbroman.phrasemaster.FilmTest $APP.test/androidx.test.runner.AndroidJUnitRunner | tee tests.log
  adb logcat -d -s FILM
  adb pull /data/local/tmp/pictures .
  for f in pictures/*.png; do
    convert "$f" -colors 255 "$f.small.png"; base64 -w8000 "$f.small.png" | sed "s/^/PICTURE $(basename "$f" .png) /"
  done
  grep -qE '^OK \(' tests.log; exit
fi
adb shell am instrument -w $APP.test/androidx.test.runner.AndroidJUnitRunner | tee tests.log
tour() { adb shell am instrument -w -e class uk.newbroman.phrasemaster.TourTest -e tag "$1" $APP.test/androidx.test.runner.AndroidJUnitRunner | tail -3; }
for l in de bg ja vi; do adb shell cmd locale set-app-locales $APP --user current --locales $l; tour $l; done
adb shell cmd locale set-app-locales $APP --user current --locales en-GB; adb shell settings put system font_scale 2.0; tour large
adb shell settings put system font_scale 1.15
adb shell wm size 1600x2560; adb shell wm density 320; tour tablet
adb shell wm size 1800x900; adb shell wm density 320; tour landscape
adb shell wm size reset; adb shell wm density reset
adb pull /data/local/tmp/pictures . || true
for f in pictures/*.png; do
  [ -e "$f" ] || continue
  convert "$f" -resize 50% -colors 64 "$f.small.png" && mv "$f.small.png" "$f"
  base64 -w8000 "$f" | sed "s/^/PICTURE $(basename "$f" .png) /"
done
grep -qE '^OK \(' tests.log
