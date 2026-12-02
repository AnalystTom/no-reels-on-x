package dev.singleswipe;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayDeque;
import java.util.List;

public final class SwipeService extends AccessibilityService {
    private static final int NO_WINDOW = -1;
    private static final int MAX_SCAN_NODES = 600;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable scan = () -> {
        scanPending = false;
        refreshPlayer();
    };
    private boolean scanPending;
    private boolean replaying;
    private String xActivity;
    private int playerId = NO_WINDOW;
    private final Rect coveredBounds = new Rect();
    private WindowManager windowManager;
    private WindowManager.LayoutParams layout;
    private View overlay;
    private float slop;
    private float startX;
    private float startY;
    private float maxX;
    private float maxY;
    private long startedAt;
    private boolean singleTouch;

    @Override
    protected void onServiceConnected() {
        windowManager = getSystemService(WindowManager.class);
        slop = ViewConfiguration.get(this).getScaledTouchSlop();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (windowManager == null) {
            return;
        }
        boolean fromX = SwipeRules.X_PACKAGE.contentEquals(String.valueOf(event.getPackageName()));
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && fromX) {
            PlayerCheck.window(event.getClassName());
            if (isXActivity(event.getClassName())) {
                xActivity = event.getClassName().toString();
            }
        }
        // Content events arrive many times a second during playback; batch them into one tree scan.
        if ((fromX || overlay != null || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) && !scanPending) {
            scanPending = true;
            main.postDelayed(scan, 250);
        }
    }

    private void refreshPlayer() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return; // Transient during shade and unlock transitions; keep the current state.
        }
        int found = NO_WINDOW;
        StringBuilder seen = PlayerCheck.running() ? new StringBuilder() : null;
        if (root != null && SwipeRules.X_PACKAGE.equals(String.valueOf(root.getPackageName()))) {
            Rect window = new Rect();
            root.getBoundsInScreen(window);
            if (SwipeRules.isPlayer(SwipeRules.X_PACKAGE, xActivity) || hasReelPager(root, window.height(), seen)) {
                found = root.getWindowId();
            }
        }
        if (found != playerId) {
            removeOverlay();
        }
        playerId = found;
        updateOverlay();
        if (seen != null && root != null && SwipeRules.X_PACKAGE.equals(String.valueOf(root.getPackageName()))) {
            PlayerCheck.sample(seen.toString(), found != NO_WINDOW, overlay != null);
        }
    }

    // X draws the swipe-to-next video viewer as a vertical pager whose current page fills the screen.
    private static boolean hasReelPager(AccessibilityNodeInfo root, int windowHeight, StringBuilder seen) {
        ArrayDeque<AccessibilityNodeInfo> pending = new ArrayDeque<>();
        Rect bounds = new Rect();
        pending.add(root);
        for (int visited = 0; !pending.isEmpty() && visited < MAX_SCAN_NODES; visited++) {
            AccessibilityNodeInfo node = pending.removeFirst();
            if (node.isScrollable()) {
                node.getBoundsInScreen(bounds);
                String direction = direction(node);
                int page = tallestDescendant(node, 3, bounds);
                // Lists and pagers expose CollectionInfo; a plain scroll view's content wrapper always fills it.
                boolean paged = node.getCollectionInfo() != null;
                if (seen != null && seen.length() < 600) {
                    seen.append(shortName(node.getClassName())).append(' ').append(direction)
                            .append(paged ? " list " : " plain ")
                            .append(percent(bounds.height(), windowHeight)).append("%/")
                            .append(percent(page, bounds.height())).append("%; ");
                }
                if (paged && "vertical".equals(direction) && SwipeRules.isReelPager(windowHeight, bounds.height(), page)) {
                    return true;
                }
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null && child.isVisibleToUser()) {
                    pending.addLast(child);
                }
            }
        }
        return false;
    }

    private static int tallestDescendant(AccessibilityNodeInfo node, int depth, Rect within) {
        int tallest = 0;
        Rect bounds = new Rect();
        for (int i = 0; depth > 0 && i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null || !child.isVisibleToUser()) {
                continue;
            }
            child.getBoundsInScreen(bounds);
            if (bounds.intersect(within)) {
                tallest = Math.max(tallest, bounds.height());
            }
            tallest = Math.max(tallest, tallestDescendant(child, depth - 1, within));
        }
        return tallest;
    }

    private static String direction(AccessibilityNodeInfo node) {
        List<AccessibilityNodeInfo.AccessibilityAction> actions = node.getActionList();
        if (actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP)
                || actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                || Build.VERSION.SDK_INT >= 29
                && (actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_PAGE_UP)
                || actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_PAGE_DOWN))) {
            return "vertical";
        }
        if (actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT)
                || actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT)) {
            return "horizontal";
        }
        AccessibilityNodeInfo.CollectionInfo info = node.getCollectionInfo();
        if (info != null && info.getRowCount() > 1 && info.getColumnCount() <= 1) {
            return "vertical";
        }
        if (info != null && info.getRowCount() <= 1 && info.getColumnCount() > 1) {
            return "horizontal";
        }
        // Unknown axis could be X's horizontal tab pager; treat it as not a reel viewer.
        return "unknown";
    }

    private static int percent(int part, int whole) {
        return whole <= 0 ? 0 : Math.round(100f * part / whole);
    }

    private static String shortName(CharSequence className) {
        String name = String.valueOf(className);
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private boolean isXActivity(CharSequence className) {
        if (className == null) {
            return false;
        }
        try {
            getPackageManager().getActivityInfo(new ComponentName(SwipeRules.X_PACKAGE, className.toString()), 0);
            return true;
        } catch (PackageManager.NameNotFoundException absent) {
            return false;
        }
    }

    private Rect focusedPlayerBounds() {
        if (playerId == NO_WINDOW) {
            return null;
        }
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.getId() == playerId && window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                    && window.isFocused()) {
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null || !SwipeRules.X_PACKAGE.equals(String.valueOf(root.getPackageName()))) {
                    return null;
                }
                Rect bounds = new Rect();
                window.getBoundsInScreen(bounds);
                return bounds.isEmpty() ? null : bounds;
            }
        }
        return null;
    }

    private void updateOverlay() {
        Rect bounds = focusedPlayerBounds();
        if (bounds == null) {
            removeOverlay();
            return;
        }
        if (overlay != null && coveredBounds.equals(bounds)) {
            return;
        }
        removeOverlay();

        layout = new WindowManager.LayoutParams(bounds.width(), bounds.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.getAbsoluteGravity(Gravity.TOP | Gravity.START, View.LAYOUT_DIRECTION_LTR);
        layout.x = bounds.left;
        layout.y = bounds.top;
        if (Build.VERSION.SDK_INT >= 30) {
            layout.setFitInsetsTypes(0);
        }

        View view = new View(this);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.setOnTouchListener(this::onPlayerTouch);
        try {
            windowManager.addView(view, layout);
            overlay = view;
            coveredBounds.set(bounds);
        } catch (WindowManager.BadTokenException unavailable) {
            layout = null;
        }
    }

    private boolean onPlayerTouch(View view, MotionEvent event) {
        if (replaying) {
            return true; // Our own replayed gesture reached the overlay before it went untouchable.
        }
        float dx = event.getRawX() - startX;
        float dy = event.getRawY() - startY;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getRawX();
                startY = event.getRawY();
                startedAt = event.getEventTime();
                maxX = maxY = 0;
                singleTouch = true;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                singleTouch = false;
                break;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                maxX = Math.max(maxX, Math.abs(dx));
                maxY = Math.max(maxY, Math.abs(dy));
                if (singleTouch && event.getActionMasked() == MotionEvent.ACTION_UP) {
                    long duration = event.getEventTime() - startedAt;
                    SwipeRules.Action action = SwipeRules.classify(dx, dy, maxX, maxY, slop);
                    PlayerCheck.gesture(action);
                    forwardAllowedGesture(view, action, dx, duration);
                }
                break;
            default:
                break;
        }
        return true;
    }

    private void forwardAllowedGesture(View view, SwipeRules.Action action, float dx, long elapsed) {
        if (action == SwipeRules.Action.BLOCK || !coveredBounds.equals(focusedPlayerBounds())) {
            return;
        }
        if (!coveredBounds.contains((int) startX, (int) startY)) {
            return;
        }
        Path path = new Path();
        path.moveTo(startX, startY);
        if (action == SwipeRules.Action.HORIZONTAL) {
            float endX = Math.max(coveredBounds.left, Math.min(startX + dx, coveredBounds.right - 1));
            path.lineTo(endX, startY);
        }
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, Math.max(1, Math.min(elapsed, 1000))))
                .build();

        replaying = true;
        setTouchable(view, false);
        // Give WindowManager a traversal to apply the touchability change before replay.
        view.postOnAnimation(() -> view.postOnAnimation(() -> {
            if (overlay != view) {
                return;
            }
            if (!coveredBounds.equals(focusedPlayerBounds())) {
                updateOverlay();
                return;
            }
            boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
                @Override
                public void onCompleted(GestureDescription completed) {
                    setTouchable(view, true);
                }

                @Override
                public void onCancelled(GestureDescription cancelled) {
                    setTouchable(view, true);
                }
            }, null);
            if (!accepted) {
                setTouchable(view, true);
            }
        }));
    }

    private void setTouchable(View view, boolean touchable) {
        if (overlay != view) {
            return;
        }
        if (touchable) {
            replaying = false;
            layout.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            layout.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        windowManager.updateViewLayout(view, layout);
    }

    private void removeOverlay() {
        if (overlay != null) {
            windowManager.removeViewImmediate(overlay);
            overlay = null;
            layout = null;
            replaying = false;
            coveredBounds.setEmpty();
        }
    }

    @Override
    public void onInterrupt() {
        playerId = NO_WINDOW;
        removeOverlay();
    }

    @Override
    public void onDestroy() {
        main.removeCallbacks(scan);
        removeOverlay();
        super.onDestroy();
    }
}
