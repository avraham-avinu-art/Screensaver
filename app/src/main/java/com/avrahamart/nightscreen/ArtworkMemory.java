package com.avrahamart.nightscreen;
import android.graphics.Bitmap;
/** Bound the retained drawing bitmap to the visible frame (max 1024px per side). */
final class ArtworkMemory {
    static Bitmap fit(Bitmap source, int width, int height) {
        if (source == null || source.isRecycled()) return null;
        int target = Math.min(1024, Math.max(256, Math.max(width, height)));
        int largest = Math.max(source.getWidth(), source.getHeight());
        if (largest <= target) return source;
        float scale = target / (float) largest;
        try { return Bitmap.createScaledBitmap(source, Math.max(1, Math.round(source.getWidth()*scale)),
                Math.max(1, Math.round(source.getHeight()*scale)), true); }
        catch (RuntimeException | OutOfMemoryError ignored) { return source; }
    }
}
