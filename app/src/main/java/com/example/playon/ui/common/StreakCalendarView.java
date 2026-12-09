package com.example.playon.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.example.playon.R;
import com.example.playon.domain.StreakCalculator;
import com.example.playon.domain.StreakCalculator.DayState;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Kalender streak satu bulan, Senin di kolom pertama (plan master bagian 11). Hari lari menyala
 * penuh, rest day yang masih aman redup, dan hari yang dipulihkan bergaris oranye putus-putus.
 */
public class StreakCalendarView extends View {

    private static final int COLUMNS = 7;

    @Nullable private StreakCalculator.Result streak;
    private YearMonth month = YearMonth.now();
    private LocalDate today = LocalDate.now();
    private String[] weekdays = new String[0];

    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint repairPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int brand;
    private final int brandSoft;
    private final int ink;
    private final int inkSecondary;
    private final int inkTertiary;
    private final int onBrand;
    private final int fire;
    private final int fireSoft;
    private final float cellHeight;
    private final float headerHeight;
    private final float daySize;
    @Nullable private final Typeface regular;
    @Nullable private final Typeface bold;

    public StreakCalendarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        brand = ContextCompat.getColor(context, R.color.brand);
        brandSoft = ContextCompat.getColor(context, R.color.brand_soft);
        ink = ContextCompat.getColor(context, R.color.ink);
        inkSecondary = ContextCompat.getColor(context, R.color.ink_secondary);
        inkTertiary = ContextCompat.getColor(context, R.color.ink_tertiary);
        onBrand = ContextCompat.getColor(context, R.color.on_brand);
        fire = ContextCompat.getColor(context, R.color.streak_fire);
        fireSoft = ContextCompat.getColor(context, R.color.streak_soft);
        cellHeight = getResources().getDimension(R.dimen.calendar_cell_height);
        headerHeight = getResources().getDimension(R.dimen.calendar_header_height);
        daySize = getResources().getDimension(R.dimen.calendar_day_size);
        regular = ResourcesCompat.getFont(context, R.font.inter_medium);
        bold = ResourcesCompat.getFont(context, R.font.inter_semibold);

        headPaint.setTextSize(getResources().getDimension(R.dimen.text_caption));
        headPaint.setTextAlign(Paint.Align.CENTER);
        headPaint.setColor(inkTertiary);
        headPaint.setTypeface(regular);
        dayPaint.setTextSize(getResources().getDimension(R.dimen.text_body));
        dayPaint.setTextAlign(Paint.Align.CENTER);
        fillPaint.setStyle(Paint.Style.FILL);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(getResources().getDimension(R.dimen.chart_line_width) * 0.6f);
        ringPaint.setColor(ink);
        repairPaint.setStyle(Paint.Style.STROKE);
        repairPaint.setStrokeWidth(getResources().getDimension(R.dimen.chart_line_width) * 0.6f);
        repairPaint.setColor(fire);
        float dash = getResources().getDimension(R.dimen.space_xxs) * 1.5f;
        repairPaint.setPathEffect(new DashPathEffect(new float[]{dash, dash}, 0));

        weekdays = context.getResources().getStringArray(R.array.weekday_short);
    }

    public void setData(YearMonth month, StreakCalculator.Result streak) {
        boolean resize = rows(month) != rows(this.month);
        this.month = month;
        this.streak = streak;
        this.today = streak.today;
        setContentDescription(describe());
        if (resize) {
            requestLayout();
        }
        invalidate();
    }

    private static int firstColumn(YearMonth m) {
        return m.atDay(1).getDayOfWeek().getValue() - 1;     // Senin = 0
    }

    private static int rows(YearMonth m) {
        return (firstColumn(m) + m.lengthOfMonth() + COLUMNS - 1) / COLUMNS;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = (int) Math.ceil(getPaddingTop() + getPaddingBottom() + headerHeight
                + rows(month) * cellHeight);
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = getPaddingLeft();
        float colWidth = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) COLUMNS;
        float top = getPaddingTop();

        Paint.FontMetrics hfm = headPaint.getFontMetrics();
        for (int c = 0; c < COLUMNS && c < weekdays.length; c++) {
            float cx = left + colWidth * (c + 0.5f);
            canvas.drawText(weekdays[c], cx, top + headerHeight / 2f - (hfm.ascent + hfm.descent) / 2f,
                    headPaint);
        }

        float radius = Math.min(daySize, colWidth) / 2f;
        Paint.FontMetrics dfm = dayPaint.getFontMetrics();
        int first = firstColumn(month);
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            int index = first + day - 1;
            float cx = left + colWidth * (index % COLUMNS + 0.5f);
            float cy = top + headerHeight + cellHeight * (index / COLUMNS + 0.5f);
            LocalDate date = month.atDay(day);
            DayState state = streak == null ? DayState.NONE : streak.state(date);

            int textColor;
            switch (state) {
                case RUN:
                    fillPaint.setColor(brand);
                    canvas.drawCircle(cx, cy, radius, fillPaint);
                    textColor = onBrand;
                    break;
                case REST:
                    fillPaint.setColor(brandSoft);
                    canvas.drawCircle(cx, cy, radius, fillPaint);
                    textColor = brand;
                    break;
                case REPAIRED:
                    fillPaint.setColor(fireSoft);
                    canvas.drawCircle(cx, cy, radius, fillPaint);
                    canvas.drawCircle(cx, cy, radius - repairPaint.getStrokeWidth() / 2f,
                            repairPaint);
                    textColor = fire;
                    break;
                default:
                    textColor = date.isAfter(today) ? inkTertiary : inkSecondary;
                    break;
            }
            boolean isToday = date.equals(today);
            if (isToday && state != DayState.RUN) {
                canvas.drawCircle(cx, cy, radius - ringPaint.getStrokeWidth() / 2f, ringPaint);
            }
            dayPaint.setColor(isToday && state == DayState.NONE ? ink : textColor);
            dayPaint.setTypeface(state == DayState.RUN || isToday ? bold : regular);
            canvas.drawText(String.valueOf(day), cx, cy - (dfm.ascent + dfm.descent) / 2f,
                    dayPaint);
        }
    }

    /** Untuk pembaca layar: daftar tanggal lari dan tanggal yang dipulihkan. */
    private String describe() {
        if (streak == null) {
            return "";
        }
        StringBuilder run = new StringBuilder();
        StringBuilder fixed = new StringBuilder();
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            DayState s = streak.state(month.atDay(day));
            if (s == DayState.RUN) {
                run.append(day).append(", ");
            } else if (s == DayState.REPAIRED) {
                fixed.append(day).append(", ");
            }
        }
        StringBuilder sb = new StringBuilder(getContext().getString(R.string.streak_title));
        if (run.length() > 0) {
            sb.append(". ").append(getContext().getString(R.string.streak_legend_run))
                    .append(": ").append(run, 0, run.length() - 2);
        }
        if (fixed.length() > 0) {
            sb.append(". ").append(getContext().getString(R.string.streak_legend_repaired))
                    .append(": ").append(fixed, 0, fixed.length() - 2);
        }
        return sb.toString();
    }
}
