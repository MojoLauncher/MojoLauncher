#!/usr/bin/env bash
# Runs against a fresh CI emulator, not a user's device: the uninstall clears emulator-only data.
set -Eeuo pipefail
pkg=git.artdeell.mjlaunch.debug
full=app_mojo/build/outputs/apk/full/debug/app_mojo-full-debug.apk
noruntime=app_mojo/build/outputs/apk/noruntime/debug/app_mojo-noruntime-debug.apk

failure_logs() {
  local status=$? detail
  set +e
  detail="$(adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity|git.artdeell' | tail -15; adb logcat -d -s MojoCrashReport:E AndroidRuntime:E | tail -60)"
  echo "--- launcher crash logs ---"
  echo "$detail"
  echo '--- activity state ---'
  adb shell dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity|ActivityRecord' | tail -30
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
    detail="${detail//'%'/'%25'}"
    detail="${detail//$'\n'/'%0A'}"
    detail="${detail//$'\r'/'%0D'}"
    echo "::error title=Android startup smoke test::Exit $status during $phase. $detail"
  fi
  exit "$status"
}
trap failure_logs ERR
phase=install-full

launch_and_check() {
  phase=launch
  adb logcat -c
  adb shell am start -W -n "$pkg/git.artdeell.mojo.TestStorageActivity"
  # Allow asynchronous startup and fragment inflation to complete.
  local i
  for i in $(seq 1 30); do
    if adb shell dumpsys activity activities | grep -qE 'mResumedActivity.*git.artdeell.mojo.LauncherActivity|topResumedActivity.*git.artdeell.mojo.LauncherActivity'; then
      break
    fi
    sleep 1
  done
  phase=check-foreground-activity
  adb shell dumpsys activity activities | grep -E 'mResumedActivity.*git.artdeell.mojo.LauncherActivity|topResumedActivity.*git.artdeell.mojo.LauncherActivity'
  sleep 5
  phase=check-process
  adb shell pidof "$pkg:launcher"
  if adb logcat -d -s MojoCrashReport:E AndroidRuntime:E | grep -E 'FATAL EXCEPTION|MojoCrashReport'; then
    echo 'Fatal startup error detected' >&2
    return 1
  fi
}

adb uninstall "$pkg" >/dev/null 2>&1 || true
adb install "$full"
adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
launch_and_check
phase=account-navigation
python3 scripts/android-account-smoke.py
adb shell am force-stop "$pkg"
# Verify both nightly flavours can update each other without a signature/version error.
phase=update-to-noruntime
adb install -r "$noruntime"
launch_and_check
