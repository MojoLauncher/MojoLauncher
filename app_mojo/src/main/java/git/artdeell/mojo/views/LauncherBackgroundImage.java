package git.artdeell.mojo.views;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.net.Uri;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import java.io.InputStream;
import git.artdeell.mojo.MojoApplication;

/** GIF and still-image background; decoding is off the UI thread and bounded in size. */
public class LauncherBackgroundImage extends View {
    private Movie movie;
    private Bitmap bitmap;
    private android.graphics.drawable.Drawable animated;
    private long start;
    private int generation;
    private Uri source;
    private Runnable errorListener;
    public LauncherBackgroundImage(Context context, AttributeSet attrs) { super(context, attrs); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
    public void setErrorListener(Runnable listener) { errorListener = listener; }
    public void stop() {
        generation++; source = null; movie = null;
        if (android.os.Build.VERSION.SDK_INT >= 28 && animated instanceof android.graphics.drawable.AnimatedImageDrawable)
            ((android.graphics.drawable.AnimatedImageDrawable) animated).stop();
        if (animated != null) animated.setCallback(null);
        animated = null;
        if (bitmap != null) { bitmap.recycle(); bitmap = null; }
        invalidate();
    }
    public void play(Uri uri, boolean gif) {
        if (uri.equals(source)) return;
        stop(); source = uri;
        int request = generation;
        MojoApplication.sExecutorService.execute(() -> {
            Movie decodedMovie = null; Bitmap decodedBitmap = null;
            android.graphics.drawable.Drawable decodedAnimated = null;
            try {
                if (gif) {
                    try (InputStream in = getContext().getContentResolver().openInputStream(uri)) { if (in != null) decodedMovie = Movie.decodeStream(in); }
                    if (decodedMovie == null) throw new IllegalArgumentException("Unsupported GIF");
                } else if (android.os.Build.VERSION.SDK_INT >= 28 && "image/webp".equalsIgnoreCase(getContext().getContentResolver().getType(uri))) {
                    android.graphics.ImageDecoder.Source image = android.graphics.ImageDecoder.createSource(getContext().getContentResolver(), uri);
                    decodedAnimated = android.graphics.ImageDecoder.decodeDrawable(image, (decoder, info, src) -> {
                        int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        if (max > 2048) decoder.setTargetSampleSize((max + 2047) / 2048);
                    });
                } else {
                    BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
                    try (InputStream in = getContext().getContentResolver().openInputStream(uri)) { if (in != null) BitmapFactory.decodeStream(in, null, options); }
                    if (options.outWidth <= 0 || options.outHeight <= 0) throw new IllegalArgumentException("Unsupported image");
                    options.inSampleSize = 1;
                    while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 2048) options.inSampleSize *= 2;
                    options.inJustDecodeBounds = false;
                    try (InputStream in = getContext().getContentResolver().openInputStream(uri)) { if (in != null) decodedBitmap = BitmapFactory.decodeStream(in, null, options); }
                    if (decodedBitmap == null) throw new IllegalArgumentException("Unsupported image");
                }
            } catch (Exception | OutOfMemoryError e) {
                post(() -> { if (generation == request && errorListener != null) { stop(); errorListener.run(); } });
                return;
            }
            Movie resultMovie = decodedMovie; Bitmap resultBitmap = decodedBitmap;
            android.graphics.drawable.Drawable resultAnimated = decodedAnimated;
            post(() -> {
                if (generation != request) { if (resultBitmap != null) resultBitmap.recycle(); return; }
                movie = resultMovie; bitmap = resultBitmap; animated = resultAnimated;
                if (animated != null) {
                    animated.setCallback(this);
                    if (android.os.Build.VERSION.SDK_INT >= 28 && animated instanceof android.graphics.drawable.AnimatedImageDrawable)
                        ((android.graphics.drawable.AnimatedImageDrawable) animated).start();
                }
                start = SystemClock.uptimeMillis(); invalidate();
            });
        });
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = movie != null ? movie.width() : bitmap != null ? bitmap.getWidth() : animated != null ? animated.getIntrinsicWidth() : 0;
        int h = movie != null ? movie.height() : bitmap != null ? bitmap.getHeight() : animated != null ? animated.getIntrinsicHeight() : 0;
        if (w <= 0 || h <= 0) return;
        float scale = Math.max((float)getWidth() / w, (float)getHeight() / h);
        canvas.save(); canvas.translate((getWidth() - w * scale) / 2, (getHeight() - h * scale) / 2); canvas.scale(scale, scale);
        if (movie != null) {
            int duration = movie.duration() > 0 ? movie.duration() : 1000;
            movie.setTime((int)((SystemClock.uptimeMillis() - start) % duration)); movie.draw(canvas, 0, 0);
            postInvalidateDelayed(33);
        } else if (bitmap != null) canvas.drawBitmap(bitmap, 0, 0, null);
        else { animated.setBounds(0, 0, w, h); animated.draw(canvas); }
        canvas.restore();
    }
    @Override protected boolean verifyDrawable(android.graphics.drawable.Drawable who) { return who == animated || super.verifyDrawable(who); }
    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }
}
