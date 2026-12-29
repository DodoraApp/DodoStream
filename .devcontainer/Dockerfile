# Enough to build the app and to run the desktop tests; there is no emulator.
# The Android build tools for Linux exist only for x86_64, so an ARM computer emulates it.
FROM --platform=linux/amd64 mcr.microsoft.com/devcontainers/java:21-bookworm

# Skia needs EGL and GL to draw the screens, ffmpeg makes the clips of the test add-ons.
RUN apt-get update -qq \
  && apt-get install -y -qq --no-install-recommends ffmpeg libegl1 libgl1 \
  && rm -rf /var/lib/apt/lists/*

ENV ANDROID_HOME=/opt/android-sdk
# The command line tools, checked against the sum that Google publishes. Building this image accepts the licences of the
# Android SDK (https://developer.android.com/studio/terms); Gradle then fetches the platform and build tools it needs.
RUN curl -fsSL -o /tmp/tools.zip https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip \
  && echo '004febf4fc1c08a429c3a8bb9811ce5b48c69652  /tmp/tools.zip' | sha1sum -c - \
  && mkdir -p "$ANDROID_HOME/cmdline-tools" \
  && unzip -q /tmp/tools.zip -d "$ANDROID_HOME/cmdline-tools" \
  && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
  && rm /tmp/tools.zip \
  && yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null \
  && chown -R vscode:vscode "$ANDROID_HOME"
