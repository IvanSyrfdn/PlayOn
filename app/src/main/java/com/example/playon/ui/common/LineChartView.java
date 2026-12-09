package com.example.playon.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;

import com.example.playon.R;

/**
 * Grafik garis jarak per hari (plan master bagian 11 dan 15), tanpa library chart.
 * Garis magenta dengan area lembut di bawahnya, titik di setiap hari yang sudah lewat, dan chip
 * angka navy di atas satu titik yang disorot. Hari setelah hari ini tidak digambar.
 * Mode batang ({@link #setBars}) untuk rentang panjang seperti sebulan, karena garis yang
 * turun ke nol di setiap hari istirahat sulit dibaca.
 */
public class LineChartView extends View {

    /** Format angka chip dan garis acuan. */
    public interface ValueFormatter {
        String format(double value);
    }

    private double[] values = new double[0];
    private String[] labels = new String[0];
    private int lastIndex = -1;          // hari ini: titik setelahnya tidak digambar
    private int highlight = -1;          // titik yang diberi chip
    private ValueFormatter formatter = v -> String.valueOf(v);
    private double minScale = 1;
    private boolean sparseDots;          // grafik bulanan: titik hanya di hari yang ada lari
    private boolean bars;                // gambar batang, bukan garis

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint areaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path area = new Path();
    private final RectF rect = new RectF();

    private final int brand;
    private final int ink;
    private final int inkSecondary;
    private final int inkTertiary;
    private final float dotRadius;
    private final float dotRingWidth;
    private final float labelGap;
    private final float chipPadH;
    private final float chipPadV;
    private final float chipRadius;
    private final float chipGap;
    private final float barMaxWidth;
    @Nullable private final Typeface labelFont;
    @Nullable private final Typeface labelFontBold;

    public LineChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        brand = ContextCompat.getColor(context, R.color.brand);
        ink = ContextCompat.getColor(context, R.color.ink);
        inkSecondary = ContextCompat.getColor(context, R.color.ink_secondary);
        inkTertiary = ContextCompat.getColor(context, R.color.ink_tertiary);
        int outline = ContextCompat.getColor(context, R.color.outline);

        dotRadius = getResources().getDimension(R.dimen.chart_dot_radius);
        dotRingWidth = getResources().getDimension(R.dimen.chart_dot_ring);
        labelGap = getResources().getDimension(R.dimen.space_md);
        chipPadH = getResources().getDimension(R.dimen.space_sm);
        chipPadV = getResources().getDimension(R.dimen.space_xs);
        chipRadius = getResources().getDimension(R.dimen.radius_xs);
        chipGap = getResources().getDimension(R.dimen.space_sm);
        barMaxWidth = getResources().getDimension(R.dimen.chart_bar_max_width);
        barPaint.setStyle(Paint.Style.FILL);
        stubPaint.setStyle(Paint.Style.FILL);
        stubPaint.setColor(outline);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(brand);
        linePaint.setStrokeWidth(getResources().getDimension(R.dimen.chart_line_width));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setColor(outline);
        gridPaint.setStrokeWidth(getResources().getDimension(R.dimen.chart_grid_width));
        float dash = getResources().getDimension(R.dimen.space_xs);
        gridPaint.setPathEffect(new DashPathEffect(new float[]{dash, dash}, 0));

        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setColor(ColorUtils.setAlphaComponent(brand, 0x66));
        guidePaint.setStrokeWidth(getResources().getDimension(R.dimen.chart_grid_width));

        dotFill.setStyle(Paint.Style.FILL);
        dotFill.setColor(ContextCompat.getColor(context, R.color.surface));
        dotRing.setStyle(Paint.Style.STROKE);
        dotRing.setStrokeWidth(dotRingWidth);
        dotRing.setColor(brand);

        labelFont = ResourcesCompat.getFont(context, R.font.inter_medium);
        labelFontBold = ResourcesCompat.getFont(context, R.font.inter_semibold);
        labelPaint.setTextSize(getResources().getDimension(R.dimen.text_caption));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(labelFont);

        chipPaint.setStyle(Paint.Style.FILL);
        chipPaint.setColor(ink);
        chipText.setColor(ContextCompat.getColor(context, R.color.ink_inverse));
        chipText.setTextSize(getResources().getDimension(R.dimen.text_chip));
        chipText.setTextAlign(Paint.Align.CENTER);
        chipText.setTypeface(ResourcesCompat.getFont(context, R.font.jetbrains_mono_medium));
    }

    /**
     * @param values    nilai per titik (misalnya meter per hari)
     * @param labels    label sumbu x; null pada indeks tertentu berarti tanpa label
     * @param lastIndex indeks terakhir yang digambar (hari ini); -1 untuk semua
     * @param highlight indeks yang diberi chip angka, -1 tanpa chip
     * @param minScale  skala minimum sumbu y supaya nilai kecil tidak tampak penuh
     */
    public void setData(double[] values, String[] labels, int lastIndex, int highlight,
                        double minScale, ValueFormatter formatter) {
        this.values = values == null ? new double[0] : values;
        this.labels = labels == null ? new String[0] : labels;
        this.lastIndex = lastIndex < 0 ? this.values.length - 1
                : Math.min(lastIndex, this.values.length - 1);
        this.highlight = highlight;
        this.minScale = minScale;
        this.formatter = formatter;
        setContentDescription(buildDescription());
        invalidate();
    }

    /** Untuk rentang panjang (sebulan): titik hanya di hari yang ada nilainya, hari ini, dan sorotan. */
    public void setSparseDots(boolean sparse) {
        sparseDots = sparse;
        invalidate();
    }

    /** Batang per hari (rentang panjang). Hari tanpa nilai tampil sebagai titik kecil di garis dasar. */
    public void setBars(boolean bars) {
        this.bars = bars;
        invalidate();
    }

    private String buildDescription() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i <= lastIndex && i < values.length; i++) {
            if (i < labels.length && labels[i] != null) {
                sb.append(labels[i]).append(' ');
            }
            sb.append(formatter.format(values[i])).append(". ");
        }
        return sb.toString();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.length;
        if (n == 0) {
            return;
        }
        // Tepi kiri/kanan cukup lebar untuk titik dan label pertama/terakhir.
        float inset = dotRadius * 1.4f + dotRingWidth;
        for (String label : labels) {
            if (label != null) {
                labelPaint.setTypeface(labelFontBold);
                inset = Math.max(inset, labelPaint.measureText(label) / 2f);
            }
        }
        float left = getPaddingLeft() + inset;
        float right = getWidth() - getPaddingRight() - inset;
        Paint.FontMetrics fm = labelPaint.getFontMetrics();
        float labelHeight = fm.descent - fm.ascent;
        float bottom = getHeight() - getPaddingBottom() - labelHeight - labelGap;
        Paint.FontMetrics cfm = chipText.getFontMetrics();
        float chipHeight = (cfm.descent - cfm.ascent) + 2 * chipPadV;
        float top = getPaddingTop() + chipHeight + chipGap + dotRadius;

        double max = minScale;
        for (int i = 0; i <= lastIndex; i++) {
            max = Math.max(max, values[i]);
        }

        // Garis dasar dan garis tengah putus-putus.
        canvas.drawLine(left, bottom, right, bottom, gridPaint);
        float mid = (top + bottom) / 2f;
        canvas.drawLine(left, mid, right, mid, gridPaint);

        if (bars) {
            drawBars(canvas, n, left, right, top, bottom, max, fm, cfm, chipHeight);
            return;
        }

        float step = n > 1 ? (right - left) / (n - 1) : 0;
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = n > 1 ? left + i * step : (left + right) / 2f;
            ys[i] = (float) (bottom - (values[i] / max) * (bottom - top));
        }

        if (lastIndex >= 0) {
            path.reset();
            area.reset();
            path.moveTo(xs[0], ys[0]);
            area.moveTo(xs[0], bottom);
            area.lineTo(xs[0], ys[0]);
            for (int i = 1; i <= lastIndex; i++) {
                path.lineTo(xs[i], ys[i]);
                area.lineTo(xs[i], ys[i]);
            }
            area.lineTo(xs[lastIndex], bottom);
            area.close();
            areaPaint.setShader(new LinearGradient(0, top, 0, bottom,
                    ColorUtils.setAlphaComponent(brand, 0x40),
                    ColorUtils.setAlphaComponent(brand, 0x00), Shader.TileMode.CLAMP));
            canvas.drawPath(area, areaPaint);
            if (lastIndex > 0) {
                canvas.drawPath(path, linePaint);
            }
        }

        if (highlight >= 0 && highlight <= lastIndex) {
            canvas.drawLine(xs[highlight], ys[highlight], xs[highlight], bottom, guidePaint);
        }
        for (int i = 0; i <= lastIndex; i++) {
            if (sparseDots && values[i] <= 0 && i != highlight && i != lastIndex) {
                continue;
            }
            float r = i == highlight ? dotRadius * 1.4f : dotRadius;
            canvas.drawCircle(xs[i], ys[i], r, dotFill);
            canvas.drawCircle(xs[i], ys[i], r, dotRing);
        }

        // Label sumbu x. Hari yang disorot / hari ini lebih tegas.
        float labelY = getHeight() - getPaddingBottom() - fm.descent;
        for (int i = 0; i < n && i < labels.length; i++) {
            if (labels[i] == null) {
                continue;
            }
            boolean today = i == lastIndex;
            labelPaint.setColor(today ? brand : i > lastIndex ? inkTertiary : inkSecondary);
            labelPaint.setTypeface(today ? labelFontBold : labelFont);
            canvas.drawText(labels[i], xs[i], labelY, labelPaint);
        }

        if (highlight >= 0 && highlight <= lastIndex) {
            String text = formatter.format(values[highlight]);
            float w = chipText.measureText(text) + 2 * chipPadH;
            float cx = Math.max(getPaddingLeft() + w / 2f,
                    Math.min(getWidth() - getPaddingRight() - w / 2f, xs[highlight]));
            float chipBottom = ys[highlight] - dotRadius * 1.4f - chipGap;
            rect.set(cx - w / 2f, chipBottom - chipHeight, cx + w / 2f, chipBottom);
            canvas.drawRoundRect(rect, chipRadius, chipRadius, chipPaint);
            canvas.drawText(text, cx, rect.top + chipPadV - cfm.ascent, chipText);
        }
    }
    private void drawBars(Canvas canvas, int n, float left, float right, float top, float bottom,
                          double max, Paint.FontMetrics fm, Paint.FontMetrics cfm, float chipHeight) {
        float step = n > 1 ? (right - left) / (n - 1) : 0;
        float barW = Math.min(barMaxWidth, Math.max(dotRadius, step * 0.6f));
        float radius = barW / 2f;
        float stub = dotRingWidth;
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = n > 1 ? left + i * step : (left + right) / 2f;
            float h = (float) ((values[i] / max) * (bottom - top));
            ys[i] = bottom - Math.max(h, barW);
            if (i > lastIndex || values[i] <= 0) {
                // Hari kosong / belum lewat: titik kecil di garis dasar.
                stubPaint.setColor(i > lastIndex ? gridPaint.getColor()
                        : ColorUtils.setAlphaComponent(inkTertiary, 0x99));
                canvas.drawCircle(xs[i], bottom - stub, stub, stubPaint);
                continue;
            }
            boolean strong = i == highlight || i == lastIndex;
            barPaint.setColor(strong ? brand : ColorUtils.setAlphaComponent(brand, 0x59));
            rect.set(xs[i] - barW / 2f, ys[i], xs[i] + barW / 2f, bottom);
            canvas.drawRoundRect(rect, radius, radius, barPaint);
        }

        float labelY = getHeight() - getPaddingBottom() - fm.descent;
        for (int i = 0; i < n && i < labels.length; i++) {
            if (labels[i] == null) {
                continue;
            }
            boolean today = i == lastIndex;
            labelPaint.setColor(today ? brand : i > lastIndex ? inkTertiary : inkSecondary);
            labelPaint.setTypeface(today ? labelFontBold : labelFont);
            canvas.drawText(labels[i], xs[i], labelY, labelPaint);
        }

        if (highlight >= 0 && highlight <= lastIndex && values[highlight] > 0) {
            String text = formatter.format(values[highlight]);
            float w = chipText.measureText(text) + 2 * chipPadH;
            float cx = Math.max(getPaddingLeft() + w / 2f,
                    Math.min(getWidth() - getPaddingRight() - w / 2f, xs[highlight]));
            // Chip di atas batang tertinggi yang tertutup lebarnya, supaya tidak menimpa batang tetangga.
            float barTop = ys[highlight];
            for (int i = 0; i <= lastIndex && i < n; i++) {
                if (values[i] > 0 && Math.abs(xs[i] - cx) < w / 2f + barW / 2f) {
                    barTop = Math.min(barTop, ys[i]);
                }
            }
            float chipBottom = barTop - chipGap;
            if (barTop < ys[highlight]) {
                canvas.drawLine(xs[highlight], chipBottom, xs[highlight], ys[highlight], guidePaint);
            }
            rect.set(cx - w / 2f, chipBottom - chipHeight, cx + w / 2f, chipBottom);
            canvas.drawRoundRect(rect, chipRadius, chipRadius, chipPaint);
            canvas.drawText(text, cx, rect.top + chipPadV - cfm.ascent, chipText);
        }
    }
}
