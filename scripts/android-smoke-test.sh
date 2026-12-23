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
  # The opted-in nightly must show the intro, then continue automatically.
  if [[ "${ORBIT_NIGHTLY_INTRO:-false}" == true ]]; then
    phase=check-nightly-intro
    local seen_intro=false
    for i in $(seq 1 5); do
      if adb shell dumpsys activity activities | grep -qE 'mResumedActivity.*git.artdeell.mojo.OrbitIntroActivity|topResumedActivity.*git.artdeell.mojo.OrbitIntroActivity'; then
        seen_intro=true
        break
      fi
      sleep 1
    done
    [[ "$seen_intro" == true ]] || { echo 'Nightly intro was not displayed' >&2; return 1; }
    local logo_ready=false
    for i in $(seq 1 8); do
      if adb logcat -d -s OrbitIntro:I | grep -q ORBIT_INTRO_LOGO_READY; then
        logo_ready=true
        break
      fi
      sleep 1
    done
    [[ "$logo_ready" == true ]] || { echo 'Nightly intro logo did not load' >&2; return 1; }
  fi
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
