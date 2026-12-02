package dev.singleswipe;

import android.os.SystemClock;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;

final class PlayerCheck {
    private static long until;
    private static final LinkedHashSet<String> windows = new LinkedHashSet<>();
    private static final ArrayDeque<String> samples = new ArrayDeque<>();
    private static int blocked;
    private static int passed;

    static void start() {
        windows.clear();
        samples.clear();
        blocked = passed = 0;
        until = SystemClock.elapsedRealtime() + 45_000;
    }

    static boolean running() {
        return SystemClock.elapsedRealtime() < until;
    }

    static void window(CharSequence className) {
        if (running() && className != null && windows.size() < 16) {
            windows.add(className.toString());
        }
    }

    static void sample(String scrollers, boolean recognized, boolean overlay) {
        String snapshot = "Recognized: " + recognized + ", overlay: " + overlay
                + "\nScrollers: " + (scrollers.isEmpty() ? "none" : scrollers);
        if (!snapshot.equals(samples.peekLast())) {
            if (samples.size() == 6) {
                samples.removeFirst();
            }
            samples.addLast(snapshot);
        }
    }

    static void gesture(SwipeRules.Action action) {
        if (running()) {
            if (action == SwipeRules.Action.BLOCK) {
                blocked++;
            } else {
                passed++;
            }
        }
    }

    static String finish() {
        until = 0;
        return "X Swipe Blocker 0.2.1 · Android " + android.os.Build.VERSION.RELEASE
                + "\nWindows: " + windows
                + "\nBlocked gestures: " + blocked + ", other gestures: " + passed
                + (samples.isEmpty() ? "\nNo X window sampled." : "\n" + String.join("\n", samples));
    }

    private PlayerCheck() {}
}
