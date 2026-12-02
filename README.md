# No reels on X

A free, stand-alone Android app designed to block manual vertical swipes in the official X fullscreen player. The selected video continues to play. Disable Auto-advance in X itself if X also switches videos when playback ends.

## Install and enable

1. Install the APK on an Android 8.0 or newer phone.
2. Open X Swipe Blocker and tap **Open Accessibility settings**.
3. Enable **X Swipe Blocker**, then open an individual video in the official X app.

If Android displays **Restricted setting**, see [Android Help](https://support.google.com/android/answer/12623953?hl=en-GB). To stop the blocker, turn off its Accessibility service.

Current X builds show every screen inside one activity, so the service scans X's accessibility tree instead. It treats a vertical list or pager that covers at least 80% of the window, with a visible page filling at least 95% of it, as the swipe-to-next video viewer. The older `ImmersiveMediaPlayerActivity` still matches by name. While the viewer shows, a transparent touch surface consumes vertical gestures and forwards taps and horizontal scrubs. Swipe-down-to-close is blocked too, so use Back to leave. The app does not request internet access. If an X update changes the viewer, run **Start 45-second check**: the report lists each scrollable container with its axis and size.

## Build and verify

Use JDK 21 and Android SDK 36. Run `./gradlew :app:assembleDebug :app:check` to build the APK and run Android lint and the gesture checks.

On a clean Android device, enable the service, open a video in X and wait for visible playback. Swipe up, then confirm the same video kept playing. Confirm tap controls and seeking still work. Return to the timeline and confirm normal vertical scrolling resumes. Disable the service and confirm a fullscreen swipe advances again.
