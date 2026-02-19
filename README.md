# 90-Second Bakery Blitz

Android portrait micro time-management MVP. Survive 90-second bakery runs by tapping `Prep` then `Serve`, protect combo chains, and clear 3 deterministic daily menus with one save-tray recovery per run.

## Build and test

```bash
export JAVA_HOME=/home/openclaw/.openclaw/workspace/.local/jdk-17
export ANDROID_SDK_ROOT=/home/openclaw/.openclaw/workspace/.local/android-sdk
export PATH=$JAVA_HOME/bin:$PATH
./gradlew test assembleDebug
```

## Install on emulator/device

```bash
./gradlew installDebug
```
