package ru.moykruz.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** v3.0: анимации, отмена, свайп, «потяните, чтобы обновить», две колонки. */
final class Fx {
    private Fx() {}

    static void tick(View v) { if (v != null) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); }

    static void confirmTick(View v) {
        if (v == null) return;
        v.performHapticFeedback(android.os.Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.LONG_PRESS);
    }

    static boolean animationsOn(Context c) {
        try {
            return android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Throwable t) { return true; }
    }

    /** dir: 1 — вперёд (вложенная страница), -1 — назад, 0 — смена вкладки. */
    static void enter(View v, int dir) {
        if (!animationsOn(v.getContext())) return;
        v.setAlpha(0f);
        v.setTranslationX(dir == 0 ? 0 : Ui.dp(28) * dir);
        v.setTranslationY(dir == 0 ? Ui.dp(8) : 0);
        v.animate().alpha(1f).translationX(0).translationY(0).setDuration(dir == 0 ? 170 : 210)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    // ------------------------------------------------------------------ снекбар с отменой

    static final class Snack {
        final FrameLayout host;
        View cur;
        Runnable hide;

        Snack(FrameLayout host) { this.host = host; }

        void show(String text, String action, Runnable onAction) {
            dismiss(false);
            Context c = host.getContext();
            LinearLayout bar = Ui.row(c);
            bar.setBackground(Ui.round(Ui.light ? 0xFF2B2E33 : 0xFFE9EAEC, 0, 14));
            bar.setElevation(Ui.dp(6));
            bar.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(6), Ui.dp(4));
            bar.setMinimumHeight(Ui.dp(50));
            TextView t = Ui.text(c, text, 14, Ui.light ? 0xFFF2F3F5 : 0xFF15171A, false);
            t.setMaxLines(2);
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (action != null) {
                TextView b = Ui.text(c, action, 14.5f, Ui.light ? 0xFF8AB4F8 : 0xFF1A56C4, true);
                b.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
                b.setBackground(Ui.pressable(0x00000000, 0, 10));
                b.setOnClickListener(v -> { dismiss(true); if (onAction != null) onAction.run(); tick(v); });
                bar.addView(b);
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM);
            lp.setMargins(Ui.dp(12), 0, Ui.dp(12), Ui.dp(76));
            host.addView(bar, lp);
            cur = bar;
            bar.setTranslationY(Ui.dp(40));
            bar.setAlpha(0f);
            bar.animate().translationY(0).alpha(1f).setDuration(180).start();
            hide = () -> dismiss(true);
            host.postDelayed(hide, 5000);
        }

        void dismiss(boolean animate) {
            if (hide != null) host.removeCallbacks(hide);
            hide = null;
            View v = cur;
            cur = null;
            if (v == null) return;
            if (animate && animationsOn(host.getContext()))
                v.animate().translationY(Ui.dp(30)).alpha(0f).setDuration(150).withEndAction(() -> host.removeView(v)).start();
            else host.removeView(v);
        }

        boolean visible() { return cur != null; }
    }

    // ------------------------------------------------------------------ свайп для удаления

    /** Строка уезжает вбок; если протянули дальше 35 % ширины — onSwiped. Нажатие и долгое нажатие продолжают работать. */
    @SuppressLint("ClickableViewAccessibility")
    static void swipeToDelete(View row, Runnable onSwiped) {
        final int slop = ViewConfiguration.get(row.getContext()).getScaledTouchSlop();
        final float[] st = new float[3];   // x, y, начальная прозрачность
        final boolean[] swiping = { false };
        row.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX(); st[1] = e.getRawY(); swiping[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - st[0], dy = e.getRawY() - st[1];
                    if (!swiping[0] && Math.abs(dx) > slop * 1.5f && Math.abs(dx) > Math.abs(dy) * 2) {
                        swiping[0] = true;
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        v.setPressed(false);
                        v.cancelLongPress();
                    }
                    if (swiping[0]) {
                        v.setTranslationX(dx);
                        v.setAlpha(Math.max(0.25f, 1f - Math.abs(dx) / v.getWidth()));
                        return true;
                    }
                    return false;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!swiping[0]) return false;
                    swiping[0] = false;
                    float dx = e.getRawX() - st[0];
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(dx) > v.getWidth() * 0.35f) {
                        confirmTick(v);
                        v.animate().translationX(Math.signum(dx) * v.getWidth()).alpha(0f).setDuration(140).withEndAction(onSwiped).start();
                    } else v.animate().translationX(0).alpha(1f).setDuration(160).start();
                    return true;
                default:
                    return false;
            }
        });
    }

    // ------------------------------------------------------------------ потяните, чтобы обновить

    /** ScrollView: в самом верху потянуть вниз → onRefresh. Индикатор рисуется во внешнем FrameLayout. */
    static final class PullScroll extends ScrollView {
        Runnable onRefresh;
        TextView hint;
        float startY = -1;
        boolean pulling;
        final int threshold;

        PullScroll(Context c) {
            super(c);
            threshold = Ui.dp(84);
        }

        void attachHint(FrameLayout parent) {
            hint = Ui.text(getContext(), "", 13, Ui.TEXT2, true);
            hint.setGravity(Gravity.CENTER);
            hint.setBackground(Ui.round(Ui.CARD2, Ui.BORDER, 18));
            hint.setPadding(Ui.dp(14), Ui.dp(7), Ui.dp(14), Ui.dp(7));
            hint.setElevation(Ui.dp(3));
            hint.setAlpha(0f);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.setMargins(0, Ui.dp(6), 0, 0);
            parent.addView(hint, lp);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (onRefresh != null) track(e);
            return pulling || super.onInterceptTouchEvent(e);
        }

        @Override @SuppressLint("ClickableViewAccessibility")
        public boolean onTouchEvent(MotionEvent e) {
            if (onRefresh != null && track(e)) return true;
            return super.onTouchEvent(e);
        }

        /** true — жест наш. */
        private boolean track(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startY = getScrollY() == 0 ? e.getRawY() : -1;
                    pulling = false;
                    return false;
                case MotionEvent.ACTION_MOVE: {
                    if (startY < 0) { if (getScrollY() == 0) startY = e.getRawY(); return false; }
                    float dy = e.getRawY() - startY;
                    if (!pulling && dy > Ui.dp(12) && getScrollY() == 0) pulling = true;
                    if (!pulling) return false;
                    float d = Math.max(0, dy) * 0.5f;
                    View child = getChildAt(0);
                    if (child != null) child.setTranslationY(Math.min(d, threshold * 1.3f));
                    if (hint != null) {
                        boolean ready = d >= threshold;
                        hint.setText(ready ? "Отпустите — обновлю погоду" : "Потяните, чтобы обновить погоду");
                        hint.setAlpha(Math.min(1f, d / (threshold * 0.6f)));
                        hint.setTranslationY(Math.min(d, threshold) * 0.3f);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (!pulling) { startY = -1; return false; }
                    float d = Math.max(0, e.getRawY() - startY) * 0.5f;
                    pulling = false;
                    startY = -1;
                    View child = getChildAt(0);
                    if (child != null) child.animate().translationY(0).setDuration(200).start();
                    if (hint != null) hint.animate().alpha(0f).translationY(0).setDuration(220).start();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && d >= threshold) {
                        confirmTick(this);
                        onRefresh.run();
                    }
                    return true;
                }
                default:
                    return pulling;
            }
        }
    }

    // ------------------------------------------------------------------ две колонки (планшет, альбомная ориентация)

    /**
     * Раскладывает блоки по двум колонкам «каменной кладкой». Блок начинается с заголовка раздела
     * (тег {@link #BLOCK}) и включает всё до следующего заголовка; блок уходит в более короткую колонку.
     */
    static final Object BLOCK = new Object();
    static final Object FULL = new Object();

    static final class Masonry extends ViewGroup {
        final int gap;
        final List<int[]> placed = new ArrayList<>();   // {колонка, y} для каждого ребёнка

        Masonry(Context c) { super(c); gap = Ui.dp(16); }

        @Override protected LayoutParams generateDefaultLayoutParams() { return new MarginLayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT); }
        @Override protected LayoutParams generateLayoutParams(LayoutParams p) {
            return p instanceof MarginLayoutParams ? new MarginLayoutParams((MarginLayoutParams) p) : new MarginLayoutParams(p);
        }
        @Override public LayoutParams generateLayoutParams(android.util.AttributeSet a) { return new MarginLayoutParams(getContext(), a); }
        @Override protected boolean checkLayoutParams(LayoutParams p) { return p instanceof MarginLayoutParams; }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            int inner = w - getPaddingLeft() - getPaddingRight();
            int colW = (inner - gap) / 2;
            int[] colH = { 0, 0 };
            placed.clear();
            int n = getChildCount(), i = 0, top = 0;   // top — высота «полноширинной» шапки
            while (i < n) {
                int j = i + 1;
                while (j < n && getChildAt(j).getTag() != BLOCK && getChildAt(j).getTag() != FULL && getChildAt(i).getTag() != FULL) j++;
                boolean full = getChildAt(i).getTag() == FULL;
                int col = full ? -1 : (colH[0] <= colH[1] ? 0 : 1);
                int y = full ? Math.max(colH[0], colH[1]) : colH[col];
                for (int k = i; k < j; k++) {
                    View v = getChildAt(k);
                    MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
                    if (v.getVisibility() == GONE) { placed.add(new int[] { col, y }); continue; }
                    int avail = (full ? inner : colW) - lp.leftMargin - lp.rightMargin;
                    int cw = lp.width == LayoutParams.MATCH_PARENT ? MeasureSpec.makeMeasureSpec(avail, MeasureSpec.EXACTLY)
                            : lp.width >= 0 ? MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST);
                    int ch = lp.height >= 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                    v.measure(cw, ch);
                    int topM = (y == 0 && k == i) ? 0 : lp.topMargin;
                    y += topM;
                    placed.add(new int[] { col, y });
                    y += v.getMeasuredHeight() + lp.bottomMargin;
                }
                if (full) { colH[0] = colH[1] = y; top = y; } else colH[col] = y;
                i = j;
            }
            setMeasuredDimension(w, Math.max(colH[0], colH[1]) + getPaddingTop() + getPaddingBottom());
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int inner = getWidth() - getPaddingLeft() - getPaddingRight();
            int colW = (inner - gap) / 2;
            for (int k = 0; k < getChildCount() && k < placed.size(); k++) {
                View v = getChildAt(k);
                if (v.getVisibility() == GONE) continue;
                MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
                int[] p = placed.get(k);
                int x = getPaddingLeft() + (p[0] == 1 ? colW + gap : 0) + lp.leftMargin;
                int y = getPaddingTop() + p[1];
                v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
            }
        }
    }

    /** Переложить детей вертикального списка в две колонки. Заголовки разделов помечены тегом BLOCK. */
    static ViewGroup twoColumns(LinearLayout body) {
        Masonry m = new Masonry(body.getContext());
        m.setPadding(body.getPaddingLeft(), body.getPaddingTop(), body.getPaddingRight(), body.getPaddingBottom());
        List<View> kids = new ArrayList<>();
        for (int i = 0; i < body.getChildCount(); i++) kids.add(body.getChildAt(i));
        body.removeAllViews();
        for (View v : kids) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            m.addView(v, lp == null ? new ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : lp instanceof ViewGroup.MarginLayoutParams ? new ViewGroup.MarginLayoutParams((ViewGroup.MarginLayoutParams) lp) : new ViewGroup.MarginLayoutParams(lp));
        }
        return m;
    }
}
