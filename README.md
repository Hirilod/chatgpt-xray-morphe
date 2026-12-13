# ChatGPT Xray · ARM64

1.0.3 RC1 targets ChatGPT 1.2026.293 (2629310), original four-architecture APKM. This release has desktop checks only; Android verification is pending.

1. Add `https://github.com/Hirilod/chatgpt-xray-morphe` to Morphe Manager and enable prerelease patches. Refresh the source. Experimental app versions are no longer required.
2. Select **ChatGPT Xray** (default) and the official **Clone app** patch. Keep only arm64-v8a. Install the resulting clone alongside the original.
3. Launch ChatGPT Xray. Without a profile, supported HTTPS connections go directly to their destinations, including DNS resolution outside Xray. No system VPN or bundled server profile is required.
4. Open Settings → Xray to import your own JSON. Use a single loopback SOCKS input, one VLESS + REALITY outbound, blackhole and routing rules. A new profile reloads the core and closes old tunnels. Reconnect retries the saved profile. Stop switches to direct HTTPS and persists across launches. Deleting the profile enables direct HTTPS.

With Xray enabled, the broker does not retry failed proxy connections directly. Invalid profiles can block connections until replaced or stopped. The broker supports CONNECT to port 443 only. Original TLS validation remains in the client. The main process remains restricted and uses the private :xray service in both modes. External browsers, arbitrary received sockets and indirect IPC are outside verified coverage. Microphone permission is removed; voice UI may remain. No guarantee of complete isolation or account compatibility.

## Build and verification

Run `prepare-libxray.ps1` before `./gradlew :patches:buildAndroid generatePatchesList` with Android SDK and JDK 21. The source excludes the Xray native library. The included guard harness is a reference, not a reproducible build of the prebuilt binary.

```sh
javac -d build/tests TunnelTest.java extensions/extension/src/main/java/app/template/extension/HttpsTunnel.java
java -ea -cp build/tests app.template.extension.TunnelTest
```

Append `live` to perform a direct HTTPS GET to chatgpt.com without credentials. Before promoting RC1, check fresh installation without JSON, reconnect without JSON, stop and cold restart, import and profile deletion, unavailable server without direct fallback, WebView, text and attachments on ARM64 Android. Verify traffic separately from UI status.
