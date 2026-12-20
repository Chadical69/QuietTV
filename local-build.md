# Terminal builds

Use Linux, macOS or a Linux distribution under WSL 2. In WSL keep the checkout, Linux JDK and Linux SDK under the Linux home directory. Use Windows platform-tools for a USB-connected TV if USB is attached to Windows. No Android Studio or global Gradle is needed.

1. Install a JDK 17 distribution such as Temurin, Git and unzip. Set JAVA_HOME to the JDK root and put its bin directory on PATH. On macOS use `export JAVA_HOME=$(/usr/libexec/java_home -v 17)`.
2. Download the Linux or macOS **Command line tools only** ZIP from [Android Developers](https://developer.android.com/studio#command-tools). In Bash, set TOOLS_ZIP to its absolute path. The following installs into a fresh directory. For an existing SDK, set ANDROID_HOME to that SDK and skip extraction.
3. Run the package installation after reviewing the [SDK terms](https://developer.android.com/studio/terms).

```bash
export ANDROID_HOME="$HOME/quiet-android-sdk"
mkdir -p "$ANDROID_HOME/cmdline-tools"
unzip "$TOOLS_ZIP" -d "$ANDROID_HOME/cmdline-tools"
mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
java -version
( set +o pipefail; yes 2>/dev/null | sdkmanager --licenses )
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0" \
  "platforms;android-36" "build-tools;36.0.0"
```

Keep JAVA_HOME, ANDROID_HOME and PATH in your shell profile. The TV minimum is API 28. Compile and target are [API 36](https://developer.android.com/about/versions/16/setup-sdk) with the [AGP 9.1.1 toolchain](https://developer.android.com/build/releases/agp-9-1-0-release-notes). CI also installs the requested API 34 packages.

From the repository root run

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

If an extracted ZIP lost executable bits, run `chmod +x gradlew`. Debug output is `app/build/outputs/apk/debug/app-debug.apk`. Release uses the generated debug keystore by default. For your own release signature, export QUIETTV_KEYSTORE as an absolute keystore path and KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD as environment variables before building. Never put credentials in source control.

With one connected test device or emulator, run `./gradlew :app:connectedDebugAndroidTest`. For startup metrics use a separate API 33+ test device with its normal launcher selected and run `./gradlew -Pbenchmark :benchmark:connectedBenchmarkAndroidTest`. Use the default debug signing fallback for the benchmark. The test starts and stops the target repeatedly.
