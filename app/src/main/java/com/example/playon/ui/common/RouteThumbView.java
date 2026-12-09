package com.example.playon.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.playon.R;
import com.example.playon.model.GeoPoint;

import java.util.List;

/**
 * Gambar kecil bentuk rute di daftar saran (tanpa peta). Rute yang belum dibuat digambar sebagai
 * lingkaran putus-putus.
 */
public class RouteThumbView extends View {

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float radius;
    @Nullable private List<GeoPoint> points;

    public RouteThumbView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float stroke = getResources().getDimension(R.dimen.route_thumb_stroke);
        float dash = getResources().getDimension(R.dimen.route_thumb_dash);
        radius = getResources().getDimension(R.dimen.radius_md);
        bg.setColor(ContextCompat.getColor(context, R.color.surface_variant));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(stroke);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        dashed.setStyle(Paint.Style.STROKE);
        dashed.setStrokeWidth(stroke * 0.8f);
        dashed.setColor(ContextCompat.getColor(context, R.color.ink_tertiary));
        dashed.setPathEffect(new DashPathEffect(new float[]{dash, dash}, 0));
        setColor(ContextCompat.getColor(context, R.color.brand));
    }

    public void setColor(@ColorInt int color) {
        line.setColor(color);
        invalidate();
    }

    public void setPoints(@Nullable List<GeoPoint> points) {
        this.points = points;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, radius, radius, bg);
        float pad = Math.min(w, h) * 0.18f;
        if (points == null || points.size() < 2) {
            canvas.drawCircle(w / 2, h / 2, Math.min(w, h) / 2 - pad, dashed);
            return;
        }
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;
        for (GeoPoint p : points) {
            minLat = Math.min(minLat, p.getLatitude());
            maxLat = Math.max(maxLat, p.getLatitude());
            minLon = Math.min(minLon, p.getLongitude());
            maxLon = Math.max(maxLon, p.getLongitude());
        }
        // Bujur menyempit dengan lintang; skala sama di dua sumbu supaya bentuknya tidak gepeng.
        double lonScale = Math.cos(Math.toRadians((minLat + maxLat) / 2));
        double spanX = Math.max(1e-9, (maxLon - minLon) * lonScale);
        double spanY = Math.max(1e-9, maxLat - minLat);
        double scale = Math.min((w - 2 * pad) / spanX, (h - 2 * pad) / spanY);
        double offX = (w - spanX * scale) / 2;
        double offY = (h - spanY * scale) / 2;
        path.reset();
        boolean first = true;
        for (GeoPoint p : points) {
            float x = (float) (offX + (p.getLongitude() - minLon) * lonScale * scale);
            float y = (float) (offY + (maxLat - p.getLatitude()) * scale);
            if (first) {
                path.moveTo(x, y);
                first = false;
            } else {
                path.lineTo(x, y);
            }
        }
        canvas.drawPath(path, line);
    }
}
