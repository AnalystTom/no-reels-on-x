package dev.singleswipe;

final class SwipeRules {
    static final String X_PACKAGE = "com.twitter.android";
    private static final String IMMERSIVE_PLAYER =
            "com.twitter.explore.immersivemediaplayer.ui.activity.ImmersiveMediaPlayerActivity";

    static boolean isPlayer(CharSequence packageName, CharSequence className) {
        return X_PACKAGE.contentEquals(packageName == null ? "" : packageName)
                && IMMERSIVE_PLAYER.contentEquals(className == null ? "" : className);
    }

    /** A reel viewer's pager covers most of the window and its current page fills the pager. */
    static boolean isReelPager(int windowHeight, int pagerHeight, int pageHeight) {
        return windowHeight > 0 && pagerHeight * 5 >= windowHeight * 4 && pageHeight * 20 >= pagerHeight * 19;
    }

    enum Action {
        TAP, HORIZONTAL, BLOCK
    }

    static Action classify(float dx, float dy, float maxX, float maxY, float slop) {
        if (maxX < slop && maxY < slop) {
            return Action.TAP;
        }
        if (Math.abs(dx) >= slop && Math.abs(dx) > Math.abs(dy) && maxX > maxY) {
            return Action.HORIZONTAL;
        }
        return Action.BLOCK;
    }

    private SwipeRules() {}
}
