package app.notinone;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public final class ChipGroup extends ViewGroup {
    private final int gap;

    public ChipGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
        gap = Math.round(6 * getResources().getDisplayMetrics().density);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != GONE) measureChild(child, widthSpec, heightSpec);
        }
        setMeasuredDimension(width, resolveSize(flow(width, false), heightSpec));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        flow(right - left, true);
    }

    private int flow(int width, boolean place) {
        int x = 0;
        int y = 0;
        int rowHeight = 0;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < getChildCount(); i++) {
            View chip = getChildAt(i);
            if (chip.getVisibility() == GONE) continue;
            int w = chip.getMeasuredWidth();
            int h = chip.getMeasuredHeight();
            if (x > 0 && x + w > width) {
                y += rowHeight + gap;
                x = 0;
                rowHeight = 0;
            }
            if (place) {
                int left = rtl ? width - x - w : x;
                chip.layout(left, y, left + w, y + h);
            }
            x += w + gap;
            rowHeight = Math.max(rowHeight, h);
        }
        return y + rowHeight;
    }
}
