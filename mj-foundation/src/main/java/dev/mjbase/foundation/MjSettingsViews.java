package dev.mjbase.foundation;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import static dev.mjbase.foundation.MjSettingsDimensions.*;

/** Platform Views for settings screens. The host supplies its colors, icons and action feedback. */
public final class MjSettingsViews {
    private MjSettingsViews() {}

    public static LinearLayout addCard(LinearLayout parent, int surfaceColor) {
        Context context = parent.getContext();
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int horizontal = dp(context, CARD_HORIZONTAL_PADDING_DP);
        int vertical = dp(context, CARD_VERTICAL_PADDING_DP);
        card.setPadding(horizontal, vertical, horizontal, vertical);
        GradientDrawable background = new GradientDrawable();
        background.setColor(surfaceColor);
        background.setCornerRadius(dp(context, CARD_RADIUS_DP));
        card.setBackground(background);
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(-1, -2);
        if (parent.getChildCount() > 0) placement.topMargin = dp(context, GROUP_GAP_DP);
        parent.addView(card, placement);
        return card;
    }

    public static void addHeading(LinearLayout card, String title, Drawable icon, int textColor) {
        Context context = card.getContext();
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        addIcon(header, icon, ICON_GAP_DP);
        TextView heading = text(context, title, HEADING_SP, textColor);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(header, new LinearLayout.LayoutParams(-1, -2));
        card.addView(new View(context), new LinearLayout.LayoutParams(1, dp(context, HEADING_GAP_DP)));
    }

    public static void addDivider(LinearLayout group, int outline) {
        Context context = group.getContext();
        View divider = new View(context);
        divider.setBackgroundColor((outline & 0x00ffffff) | (DIVIDER_ALPHA << 24));
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(context, 1));
        line.setMarginStart(dp(context, DIVIDER_INSET_DP));
        line.setMarginEnd(dp(context, DIVIDER_INSET_DP));
        group.addView(divider, line);
    }

    public static final class Link extends LinearLayout {
        private final String title;
        private final TextView value;

        public Link(Context context, String title, String detail, Drawable icon, Drawable trailing,
                    int textColor, int valueColor, Drawable feedback, View.OnClickListener click) {
            super(context);
            this.title = title;
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(context, LINK_HEIGHT_DP));
            int horizontal = dp(context, LINK_HORIZONTAL_PADDING_DP);
            int vertical = dp(context, LINK_VERTICAL_PADDING_DP);
            setPadding(horizontal, vertical, horizontal, vertical);
            setBackground(feedback);
            addIcon(this, icon, ICON_GAP_DP);

            LinearLayout labels = new LinearLayout(context);
            labels.setOrientation(VERTICAL);
            labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            TextView caption = text(context, title, TITLE_SP, textColor);
            caption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            labels.addView(caption);
            labels.addView(new View(context), new LayoutParams(1, dp(context, VALUE_GAP_DP)));
            value = text(context, detail, VALUE_SP, valueColor);
            labels.addView(value);
            LayoutParams labelSpace = new LayoutParams(0, -2, 1);
            labelSpace.setMarginEnd(dp(context, TRAILING_GAP_DP));
            addView(labels, labelSpace);
            addIcon(this, trailing, 0);
            setValue(detail);
            setFocusable(true);
            setOnClickListener(click);
        }

        public void setValue(String detail) {
            value.setText(detail);
            setContentDescription(TextUtils.isEmpty(detail) ? title : title + ". " + detail);
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(Button.class.getName());
        }
    }

    private static void addIcon(LinearLayout row, Drawable icon, int endMargin) {
        Context context = row.getContext();
        ImageView image = new ImageView(context);
        image.setImageDrawable(icon);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(dp(context, ICON_DP), dp(context, ICON_DP));
        placement.setMarginEnd(dp(context, endMargin));
        row.addView(image, placement);
    }

    private static TextView text(Context context, String copy, int size, int color) {
        TextView view = new TextView(context);
        view.setText(copy);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
