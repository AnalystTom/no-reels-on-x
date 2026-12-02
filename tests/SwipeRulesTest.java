package dev.singleswipe;

import static dev.singleswipe.SwipeRules.Action.*;

public final class SwipeRulesTest {
    public static void main(String[] args) {
        check(TAP, 2, 3, 4, 4);
        check(HORIZONTAL, -120, 12, 120, 12);
        check(BLOCK, 20, -200, 20, 200);
        check(BLOCK, -10, 200, 10, 200);
        check(BLOCK, 0, 0, 12, 100);
        check(BLOCK, 130, 2, 130, 170);
        check(BLOCK, 100, 100, 100, 100);

        String player = "com.twitter.explore.immersivemediaplayer.ui.activity.ImmersiveMediaPlayerActivity";
        require(SwipeRules.isPlayer("com.twitter.android", player), "X player");
        require(!SwipeRules.isPlayer("other.app", player), "other app");
        require(!SwipeRules.isPlayer("com.twitter.android", "com.twitter.android.StartActivity"), "X timeline");
        require(!SwipeRules.isPlayer(null, null), "missing window identity");
        require(SwipeRules.isReelPager(2400, 2400, 2400), "fullscreen reel page");
        require(SwipeRules.isReelPager(2400, 2200, 2120), "reel under status bar");
        require(!SwipeRules.isReelPager(2400, 2100, 900), "timeline post");
        require(!SwipeRules.isReelPager(2400, 1200, 1200), "inline carousel");
        require(!SwipeRules.isReelPager(0, 0, 0), "empty window");
        System.out.println("Swipe rules passed");
    }

    private static void check(SwipeRules.Action expected, float dx, float dy, float maxX, float maxY) {
        require(expected == SwipeRules.classify(dx, dy, maxX, maxY, 8), "gesture " + dx + ", " + dy);
    }

    private static void require(boolean value, String label) {
        if (!value) {
            throw new AssertionError(label);
        }
    }
}
