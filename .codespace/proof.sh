#!/usr/bin/env bash
# Codespace agent-factory proof: runs unattended inside codespace, no permission cards.
set +e
exec > >(tee -a /tmp/proof.log) 2>&1
echo "=== PROOF START $(date -u +%FT%TZ) ==="
echo "host=$(hostname) user=$(whoami) pwd=$(pwd)"
echo "--- resources ---"; nproc; free -h; df -h / /workspaces 2>/dev/null
echo "--- tools ---"
for t in java python3 node git gradle; do echo -n "$t: "; command -v $t || echo MISSING; done
java -version 2>&1 | head -2; python3 --version; node --version; git --version; gradle --version 2>/dev/null | head -5
# Android SDK cmdline tools
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}" ANDROID_SDK_ROOT="$ANDROID_HOME"
if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "--- installing android cmdline tools ---"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  cd /tmp && curl -sSL -o cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip \
    && unzip -q -o cmdtools.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
yes | sdkmanager --licenses >/dev/null 2>&1
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0" 2>&1 | tail -3
echo "sdk platforms:"; ls "$ANDROID_HOME/platforms" 2>/dev/null
cd /workspaces/* 2>/dev/null || cd "$HOME"
echo "repo pwd=$(pwd) branch=$(git branch --show-current 2>/dev/null)"
echo "sdk.dir=$ANDROID_HOME" > local.properties
# Agent loop proof: edit file, run test, record
echo "agent-edit $(date -u +%FT%TZ) codespace=$(hostname)" >> .codespace/agent-proof.txt
START=$(date +%s)
gradle :app:testDebugUnitTest :app:assembleDebug --console=plain > /tmp/gradle.log 2>&1
RC=$?
END=$(date +%s)
echo "gradle_rc=$RC seconds=$((END-START))"
tail -20 /tmp/gradle.log
ls -lh app/build/outputs/apk/debug/app-debug.apk 2>/dev/null && sha256sum app/build/outputs/apk/debug/app-debug.apk
# Write proof report and push to proof branch
mkdir -p .codespace
{
  echo "# Codespace proof $(date -u +%FT%TZ)"
  echo "host=$(hostname) cpus=$(nproc)"
  free -h; df -h / | tail -1
  java -version 2>&1 | head -1; python3 --version; node --version
  echo "gradle_rc=$RC seconds=$((END-START))"
  ls -lh app/build/outputs/apk/debug/app-debug.apk 2>/dev/null
  sha256sum app/build/outputs/apk/debug/app-debug.apk 2>/dev/null
  tail -5 /tmp/gradle.log
} > .codespace/PROOF.md
git config user.email "codespace-factory@local"; git config user.name "Codespace Factory"
git checkout -B codespace-proof
git add .codespace/PROOF.md .codespace/agent-proof.txt
git commit -m "codespace proof: compile rc=$RC" && git push -f origin codespace-proof
echo "push_rc=$?"
echo "=== PROOF END $(date -u +%FT%TZ) ==="
