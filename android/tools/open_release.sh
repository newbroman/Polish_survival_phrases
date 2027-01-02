#!/usr/bin/env bash
# Opens the shrunk (R8) release build on an emulator, walks through its screens and fails if it crashes or an object
# cannot be made by name. Unit and screen tests use the debug build, which is not shrunk. Run from android/. $1: API level.
set -euo pipefail
API="${1:-33}"; SDK="${ANDROID_HOME:-$HOME/android-sdk}"; IMG="system-images;android-$API;google_apis;x86_64"
export ANDROID_AVD_HOME="$HOME/.android/avd"; mkdir -p "$ANDROID_AVD_HOME"
export PATH="$SDK/platform-tools:$SDK/emulator:$SDK/cmdline-tools/latest/bin:$PATH"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
[ "${GITHUB_ACTIONS:-}" = true ] && sudo rm -rf /usr/share/dotnet /opt/ghc /usr/share/swift "$SDK"/ndk
( ./gradlew --no-daemon :app:assembleRelease > gradle.log 2>&1 ) & BUILD=$!
yes | sdkmanager --licenses > /dev/null 2>&1 || true
sdkmanager "platform-tools" "emulator" "build-tools;36.0.0" "$IMG" > /dev/null
echo no | avdmanager create avd -n shrunk -k "$IMG" --force > /dev/null
sed -i '/^disk.dataPartition.size/d; /^hw.lcd\./d; /^skin\./d; /^showDeviceFrame/d' "$ANDROID_AVD_HOME/shrunk.avd/config.ini"
printf '%s\n' disk.dataPartition.size=2G hw.lcd.width=1080 hw.lcd.height=2408 hw.lcd.density=480 skin.name=1080x2408 skin.path=1080x2408 >> "$ANDROID_AVD_HOME/shrunk.avd/config.ini"
emulator -avd shrunk -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect -memory 3072 > emulator.log 2>&1 &
wait $BUILD || { tail -40 gradle.log; exit 1; }
# a throwaway key: this build is only for the emulator
keytool -genkeypair -keystore throwaway.p12 -storetype pkcs12 -storepass throwaway -alias t -keyalg RSA -validity 2 -dname CN=t 2> /dev/null
"$SDK/build-tools/36.0.0/apksigner" sign --ks throwaway.p12 --ks-pass pass:throwaway --out shrunk.apk app/build/outputs/apk/release/app-release-unsigned.apk
booted=
for _ in $(seq 1 100); do
  [ "$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { booted=1; break; }; sleep 3
done
[ -n "$booted" ] || { tail -40 emulator.log; exit 1; }
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent 82
# as if Google Play had installed it, so that the supporter payments start too
adb install -r -g -i com.android.vending shrunk.apk
python3 tools/open_release.py
