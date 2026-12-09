package com.example.playon.ui.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.example.playon.R;
import com.example.playon.domain.Initials;

/** Avatar bulat: foto profil, atau inisial nama kalau tanpa foto, atau ikon orang untuk tamu. */
public class AvatarView extends View {

    private enum Mode { GUEST, INITIALS, PHOTO }

    private final Paint initialsBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guestBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint initialsStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint photoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix photoMatrix = new Matrix();
    private final Drawable guestIcon;

    private Mode mode = Mode.GUEST;
    private String initials = "";
    @Nullable private Bitmap photo;

    public AvatarView(Context context) {
        this(context, null);
    }

    public AvatarView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AvatarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initialsBg.setColor(ContextCompat.getColor(context, R.color.avatar_bg));
        initialsStroke.setColor(ContextCompat.getColor(context, R.color.outline));
        initialsStroke.setStyle(Paint.Style.STROKE);
        initialsStroke.setStrokeWidth(context.getResources().getDimension(R.dimen.stroke_thin));
        guestBg.setColor(ContextCompat.getColor(context, R.color.surface_variant));
        textPaint.setColor(ContextCompat.getColor(context, R.color.avatar_text));
        textPaint.setTextAlign(Paint.Align.CENTER);
        Typeface bold = isInEditMode() ? null : ResourcesCompat.getFont(context, R.font.inter_bold);
        textPaint.setTypeface(bold != null ? bold : Typeface.DEFAULT_BOLD);

        Drawable icon = ContextCompat.getDrawable(context, R.drawable.ic_profile);
        guestIcon = DrawableCompat.wrap(icon.mutate());
        DrawableCompat.setTint(guestIcon, ContextCompat.getColor(context, R.color.ink_secondary));
    }

    public void setGuest() {
        mode = Mode.GUEST;
        photo = null;
        invalidate();
    }

    /** Tampilkan foto langsung, misalnya pratinjau sebelum akun dibuat. */
    public void setPhoto(Bitmap bmp) {
        mode = Mode.PHOTO;
        photo = bmp;
        photoPaint.setShader(new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        updatePhotoMatrix();
        invalidate();
    }

    /** @param photoPath path file foto di penyimpanan internal app, null kalau tanpa foto */
    public void setUser(String name, @Nullable String photoPath) {
        Bitmap bmp = photoPath != null ? BitmapFactory.decodeFile(photoPath) : null;
        if (bmp != null) {
            setPhoto(bmp);
            return;
        }
        mode = Mode.INITIALS;
        photo = null;
        initials = Initials.of(name);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float d = Math.min(w, h);
        textPaint.setTextSize(d * 0.4f);
        int inset = Math.round(d * 0.22f);
        int left = Math.round((w - d) / 2f) + inset;
        int top = Math.round((h - d) / 2f) + inset;
        guestIcon.setBounds(left, top, left + Math.round(d) - 2 * inset, top + Math.round(d) - 2 * inset);
        updatePhotoMatrix();
    }

    /** Center-crop foto ke ukuran view. */
    private void updatePhotoMatrix() {
        if (photo == null || getWidth() == 0) {
            return;
        }
        float scale = Math.max(getWidth() / (float) photo.getWidth(),
                getHeight() / (float) photo.getHeight());
        float dx = (getWidth() - photo.getWidth() * scale) / 2f;
        float dy = (getHeight() - photo.getHeight() * scale) / 2f;
        photoMatrix.setScale(scale, scale);
        photoMatrix.postTranslate(dx, dy);
        photoPaint.getShader().setLocalMatrix(photoMatrix);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f;
        switch (mode) {
            case PHOTO:
                canvas.drawCircle(cx, cy, r, photoPaint);
                break;
            case INITIALS:
                canvas.drawCircle(cx, cy, r, initialsBg);
                canvas.drawCircle(cx, cy, r - initialsStroke.getStrokeWidth() / 2f, initialsStroke);
                float baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
                canvas.drawText(initials, cx, baseline, textPaint);
                break;
            default:
                canvas.drawCircle(cx, cy, r, guestBg);
                guestIcon.draw(canvas);
        }
    }
}
