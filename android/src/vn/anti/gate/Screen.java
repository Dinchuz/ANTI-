package vn.anti.gate;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

final class Screen {
    static final int INK = 0xff11111d, CARD = 0xff211f31, BORDER = 0xff423d55;
    static final int PEACH = 0xffffcca3, WHITE = 0xfffaf6f3, MUTED = 0xffc4bfd2;
    private final Context context;
    final LinearLayout body, footer;
    final ScrollView scroller;
    final boolean small;
    private final float density;
    private final java.util.List<View> collapsible = new java.util.ArrayList<>();

    Screen(Activity context, String caption, Runnable settings) {
        this(context.getWindow(), caption, settings);
    }

    Screen(Window window, String caption, Runnable settings) {
        this(window, caption, settings, null);
    }

    static Screen preferences(Activity activity, String title, Runnable back) {
        Screen ui = new Screen(activity.getWindow(), title, null, back);
        ui.body.setGravity(Gravity.TOP);
        return ui;
    }

    private Screen(Window window, String caption, Runnable settings, Runnable back) {
        context = window.getContext();
        density = context.getResources().getDisplayMetrics().density;
        int height = context.getResources().getConfiguration().screenHeightDp;
        int width = context.getResources().getConfiguration().screenWidthDp;
        small = height < 660 || width < 350;
        if (window.getCurrentFocus() != null) {
            context.getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(window.getCurrentFocus().getWindowToken(), 0);
        }
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(INK);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets p = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(p.left, p.top, p.right, p.bottom);
                collapse(insets.isVisible(WindowInsets.Type.ime())
                        && height - (p.bottom + p.top) / density < 375);
                return insets;
            });
        }
        LinearLayout column = stack();
        column.setPadding(dp(small ? 15 : 20), dp(small ? 4 : 10),
                dp(small ? 15 : 20), dp(small ? 12 : 20));
        root.addView(column, new FrameLayout.LayoutParams(width > 500 ? dp(500) : MATCH_PARENT,
                MATCH_PARENT, Gravity.CENTER_HORIZONTAL));
        LinearLayout header = row();
        ImageView mark = new ImageView(context);
        mark.setImageResource(R.drawable.mark);
        if (back != null) {
            ImageButton arrow = new ImageButton(context);
            arrow.setImageResource(R.drawable.nav_back);
            arrow.setColorFilter(WHITE);
            arrow.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                    pill(INK, 0), null));
            arrow.setContentDescription("Quay lại");
            arrow.setOnClickListener(v -> back.run());
            header.addView(arrow, dp(48), dp(48));
            TextView heading = text(caption, 22, WHITE, true);
            if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
            heading.setPadding(dp(4), 0, dp(8), 0);
            header.addView(heading, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            header.addView(mark, dp(23), dp(26));
        } else {
            header.addView(mark, dp(23), dp(26));
            TextView name = text("ANTI", 17, WHITE, true);
            name.setLetterSpacing(.18f);
            name.setPadding(dp(8), 0, 0, 0);
            header.addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            TextView hint = text(caption, 15, MUTED, false);
            hint.setSingleLine();
        hint.setEllipsize(TextUtils.TruncateAt.END);
        hint.setMaxWidth(dp(Math.max(80, width - 170)));
        header.addView(hint);
            if (settings != null) {
                TextView menu = text("Cài đặt", 15, PEACH, true);
                menu.setGravity(Gravity.CENTER);
                menu.setPadding(dp(17), 0, 0, 0);
                menu.setOnClickListener(v -> settings.run());
                header.addView(menu, WRAP_CONTENT, dp(48));
            }
        }
        header.setMinimumHeight(dp(small ? 42 : 52));
        column.addView(header, MATCH_PARENT, WRAP_CONTENT);
        collapsible.add(header);
        if (Build.VERSION.SDK_INT < 30) column.addOnLayoutChangeListener(
                (view, l, t, r, b, ol, ot, or, ob) -> column.post(() ->
                        collapse(b - t < dp(365) && window.getCurrentFocus() instanceof EditText)));
        scroller = new ScrollView(context);
        scroller.setFillViewport(true);
        scroller.setVerticalScrollBarEnabled(false);
        column.addView(scroller, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        body = stack();
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding(0, dp(6), 0, dp(10));
        scroller.addView(body, MATCH_PARENT, WRAP_CONTENT);
        footer = stack();
        column.addView(footer, MATCH_PARENT, WRAP_CONTENT);
        window.setContentView(root);
    }

    // A searchable list owns its scrolling. Keep the same insets and header.
    LinearLayout listArea() {
        LinearLayout column = (LinearLayout)scroller.getParent();
        int position = column.indexOfChild(scroller);
        column.removeView(scroller);
        LinearLayout area = stack();
        column.addView(area, position, scroller.getLayoutParams());
        return area;
    }

    int dp(int value) { return Math.round(value * density); }

    private void collapse(boolean typing) {
        int visibility = typing ? View.GONE : View.VISIBLE;
        for (View item : collapsible) item.setVisibility(visibility);
    }

    void collapseLastWhileTyping() {
        collapsible.add(body.getChildAt(body.getChildCount() - 1));
    }

    LinearLayout row() {
        LinearLayout group = new LinearLayout(context);
        group.setGravity(Gravity.CENTER_VERTICAL);
        return group;
    }

    LinearLayout stack() {
        LinearLayout group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(dp(3), 1);
        return v;
    }

    void add(LinearLayout parent, View view, int above) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        p.topMargin = dp(above);
        parent.addView(view, p);
    }

    void half(LinearLayout row, View view) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
        if (row.getChildCount() > 0) p.leftMargin = dp(9);
        row.addView(view, p);
    }

    void scene(boolean large) {
        scene(large, 0);
    }

    void scene(boolean large, int reserve) {
        int height = context.getResources().getConfiguration().screenHeightDp;
        if (height < 490) return;
        int size = large ? Math.min(240, Math.max(70, height - 540))
                : Math.min(193, Math.max(0, height - 604));
        size -= reserve;
        if (size < 66) return;
        ImageView art = new ImageView(context);
        art.setImageResource(R.drawable.door);
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        body.addView(art, MATCH_PARENT, dp(size));
    }

    void title(String value) {
        TextView h = text(value, small ? 27 : 32, WHITE, true);
        h.setLetterSpacing(-.035f);
        h.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        h.setPadding(0, dp(6), 0, dp(small ? 9 : 17));
        body.addView(h, MATCH_PARENT, WRAP_CONTENT);
    }

    void detail(String value) {
        TextView label = text(value, small ? 16 : 18, MUTED, false);
        label.setGravity(Gravity.CENTER);
        label.setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);
        label.setPadding(dp(6), 0, dp(6), dp(10));
        add(body, label, 0);
    }

    TextView accent(String value) {
        TextView label = text(value, small ? 15 : 16, PEACH, true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(5), 0, dp(6));
        add(body, label, 0);
        return label;
    }

    void link(String value, Runnable run) {
        Button b = button(value, false, run);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                pill(INK, 0), null));
        b.setTextColor(PEACH);
        b.setTextSize(16);
        b.setMinimumHeight(dp(48));
        b.setMinHeight(dp(48));
        add(body, b, 2);
    }

    void section(String label) {
        TextView v = text(label, 18, PEACH, true);
        if (Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
        add(body, v, 21);
    }

    GradientDrawable pill(int background, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(17));
        if (border != 0) shape.setStroke(dp(1), border);
        return shape;
    }

    Button button(String value, boolean primary, Runnable run) {
        Button b = new Button(context);
        b.setAllCaps(false);
        b.setLetterSpacing(0);
        b.setText(value);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(primary ? (small ? 18 : 20) : (small ? 16 : 17));
        b.setTextColor(primary ? 0xff27192a : WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(primary ? (small ? 60 : 68) : (small ? 49 : 55)));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(6), dp(8), dp(6), dp(8));
        b.setStateListAnimator(null);
        GradientDrawable shape = pill(primary ? PEACH : CARD, primary ? 0 : BORDER);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(
                primary ? 0x35000000 : 0x33ffffff), shape, null));
        b.setOnClickListener(v -> run.run());
        return b;
    }

    void main(String caption, Runnable run) { add(footer, button(caption, true, run), 5); }
    void minor(String caption, Runnable run) { add(footer, button(caption, false, run), 9); }
    void option(String caption, Runnable run) { add(body, button(caption, false, run), 9); }

    EditText input(String hint, String content, boolean multiline) {
        EditText field = new EditText(context);
        field.setTextSize(17);
        field.setTextColor(WHITE);
        field.setHintTextColor(0xffaaa5bb);
        field.setHint(hint);
        field.setText(content);
        field.setBackground(pill(CARD, BORDER));
        field.setPadding(dp(15), dp(13), dp(15), dp(13));
        field.setSingleLine(!multiline);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        field.setMinHeight(dp(55));
        add(body, field, 8);
        return field;
    }

    void need(int which, LinearLayout row, Runnable tap) {
        Button b = button(Ledger.NEEDS[which], false, tap);
        b.setMinHeight(dp(small ? 54 : 64));
        b.setCompoundDrawablesWithIntrinsicBounds(new Face(which, dp(small ? 23 : 27)), null, null, null);
        b.setPadding(dp(small ? 10 : 14), dp(6), dp(6), dp(6));
        b.setCompoundDrawablePadding(dp(3));
        half(row, b);
    }

    private static final class Face extends Drawable {
        private final int kind, size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Face(int kind, int size) {
            this.kind = kind;
            this.size = size;
            paint.setColor(new int[]{0xffc2b3f4,0xfff4c887,0xffffa6a1,0xff91d2c6}[kind]);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(1.6f);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(size / 26f, size / 26f);
            c.drawCircle(13, 13, 11, paint);
            for (int x : new int[]{9,17}) {
                if (kind == 0) c.drawArc(x-2,8,x+2,12,10,160,false,paint);
                else if (kind == 2) {
                    int slope = x == 9 ? 1 : -1;
                    c.drawLine(x-1.5f,10-slope,x+1.5f,10+slope,paint);
                    c.drawLine(x,12,x,12.5f,paint);
                } else c.drawLine(x,10,x,11.5f,paint);
            }
            if (kind == 0) c.drawCircle(13,17,1.6f,paint);
            else if (kind == 1) c.drawLine(10,17,16,17,paint);
            else c.drawArc(9,16,17,21,205,130,false,paint);
            c.restore();
        }
    }
}
