package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Random;

/**
 * What moves around while the TV is left alone. All of it is drawn by hand, so it looks the same in a small preview.
 */
class FlexSavers {
    static final String OFF = "off";
    static final String CARD = "card";
    static final String LOGO = "logo";
    static final String THUMB = "thumb";
    static final String WALL = "wall";
    static final String SKY = "sky";
    static final String WARP = "warp";
    static final String SHUFFLE = "shuffle";
    static final String[] ALL = {CARD, LOGO, THUMB, WALL, SKY, WARP, SHUFFLE, OFF};
    static final int[] NAMES = {R.string.flex_saver_card, R.string.flex_saver_logo, R.string.flex_saver_thumb,
            R.string.flex_saver_wall, R.string.flex_saver_sky, R.string.flex_saver_warp, R.string.flex_saver_shuffle,
            R.string.flex_off};
    /** Sizes below are for a screen this high, which is what a TV has in dp */
    static final float HEIGHT = 540;
    static final int THUMB_WIDTH = 340;
    static final int THUMB_HEIGHT = 191;
    static final int WALL_WIDTH = 232;
    static final int WALL_HEIGHT = 130;
    static final int WALL_PICTURES = 20;
    static final int WALL_MIN_PICTURES = 6;
    private static final int TEXT = 0xFFF7F4EF;
    private static final int[] COLORS = {0xFFFF3347, 0xFFFF8A1F, 0xFFFFD02E, 0xFF35D07F, 0xFF27C7E8, 0xFF4C7DFF, 0xFF9B5CFF, 0xFFFF4FB4};
    private static final List<Video> sSeen = new ArrayList<>();
    private static String sLast;

    // region Videos seen lately

    /** Rows of videos on their way to the screen. The wall is made of these. */
    static void note(List<Video> videos) {
        if (videos == null) {
            return;
        }
        int added = 0;
        for (Video video : videos) {
            if (video == null || video.videoId == null || video.getCardImageUrl() == null || video.isShorts) {
                continue;
            }
            sSeen.remove(video);
            sSeen.add(video);
            if (++added == 8) {
                break;
            }
        }
        while (sSeen.size() > WALL_PICTURES) {
            sSeen.remove(0);
        }
    }

    static List<Video> seen() {
        return new ArrayList<>(sSeen);
    }

    // endregion

    static Saver create(Context context, String kind) {
        if (SHUFFLE.equals(kind)) {
            kind = pick(sLast, new Random());
            sLast = kind;
        }
        switch (kind) {
            case LOGO:
                return new Bounce(context, false);
            case THUMB:
                return new Bounce(context, true);
            case WALL:
                return new Wall(context);
            case SKY:
                return new Sky(context);
            case WARP:
                return new Warp(context);
            default:
                return new Card(context);
        }
    }

    /** Never the same one twice in a row */
    static String pick(String last, Random random) {
        String result;
        do {
            result = ALL[random.nextInt(ALL.length - 2)]; // the last two aren't screensavers
        } while (result.equals(last));
        return result;
    }

    abstract static class Saver {
        final Context context;
        final Random random = new Random();
        float width;
        /** Pixels per unit, for things drawn ahead of time */
        float density = 1;
        Video video;
        /** The video's picture, once it's loaded */
        Bitmap picture;
        /** Pictures for the wall */
        final List<Bitmap> pictures = new ArrayList<>();

        Saver(Context context) {
            this.context = context;
        }

        boolean wantsPicture() {
            return false;
        }

        boolean wantsWall() {
            return false;
        }

        /**
         * @param seconds since the last time
         */
        abstract void draw(Canvas canvas, float seconds);

        /** The size is known, or has changed */
        void onSize() {
        }

        Bitmap bitmap(float widthUnits, float heightUnits) {
            return Bitmap.createBitmap(Math.max(1, Math.round(widthUnits * density)),
                    Math.max(1, Math.round(heightUnits * density)), Bitmap.Config.ARGB_8888);
        }

        TextPaint textPaint(float size, boolean bold, int color) {
            TextPaint result = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            result.setTypeface(FlexColors.font(context, bold));
            result.setTextSize(size);
            result.setColor(color);
            return result;
        }
    }

    // region The logo

    /** The play symbol from the app's icon, folded like paper, in shades of one color. It's 154 x 176 and starts at 84, 72. */
    static void drawMark(Canvas canvas, int color) {
        Path outline = new Path();
        outline.moveTo(84, 92.5f);
        outline.cubicTo(84, 77.1f, 100.6f, 67.5f, 113.9f, 75.2f);
        outline.lineTo(228.7f, 140.9f);
        outline.cubicTo(243.6f, 149.4f, 243.6f, 170.6f, 228.7f, 179.1f);
        outline.lineTo(113.9f, 244.8f);
        outline.cubicTo(100.6f, 252.5f, 84, 242.9f, 84, 227.5f);
        outline.close();

        int layer = canvas.saveLayer(80, 60, 250, 260, null, Canvas.ALL_SAVE_FLAG);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        canvas.drawPath(outline, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        paint.setColor(shade(color, 0.6f));
        canvas.drawPath(triangle(262, 160, 84, 262, 142, 160), paint);
        paint.setColor(shade(color, 0.8f));
        canvas.drawPath(triangle(84, 262, 84, 58, 142, 160), paint);
        canvas.restoreToCount(layer);
    }

    private static Path triangle(float x1, float y1, float x2, float y2, float x3, float y3) {
        Path result = new Path();
        result.moveTo(x1, y1);
        result.lineTo(x2, y2);
        result.lineTo(x3, y3);
        result.close();
        return result;
    }

    static int shade(int color, float brightness) {
        return Color.argb(Color.alpha(color), Math.round(Color.red(color) * brightness),
                Math.round(Color.green(color) * brightness), Math.round(Color.blue(color) * brightness));
    }

    static int mix(int from, int to, float part) {
        part = Math.max(0, Math.min(1, part));
        return Color.rgb(Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * part),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * part),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * part));
    }

    // endregion

    /** The video's picture with its title and a clock, drifting slowly */
    static class Card extends Saver {
        private static final float WIDTH = 340;
        private final TextPaint mTitlePaint = textPaint(17, true, TEXT);
        private final TextPaint mAuthorPaint = textPaint(13, false, 0xFFC3BDB5);
        private final TextPaint mClockPaint = textPaint(40, true, TEXT);
        private final Paint mPicturePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final float mStart = random.nextFloat() * 1_000;
        private float mTime;
        private StaticLayout mTitle;

        Card(Context context) {
            super(context);
            mPicturePaint.setAlpha(205);
            mTitlePaint.setAlpha(205);
            mClockPaint.setAlpha(205);
        }

        @Override
        boolean wantsPicture() {
            return true;
        }

        @Override
        void draw(Canvas canvas, float seconds) {
            mTime += seconds;
            boolean known = video != null && !TextUtils.isEmpty(video.getTitle()) && video.getCardImageUrl() != null;
            if (known && mTitle == null) {
                mTitle = new StaticLayout(video.getTitle(), mTitlePaint, (int) WIDTH, Layout.Alignment.ALIGN_NORMAL, 1.1f, 0, false);
                if (mTitle.getLineCount() > 2) {
                    CharSequence text = video.getTitle().substring(0, mTitle.getLineStart(1))
                            + TextUtils.ellipsize(video.getTitle().substring(mTitle.getLineStart(1)), mTitlePaint, WIDTH, TextUtils.TruncateAt.END);
                    mTitle = new StaticLayout(text, mTitlePaint, (int) WIDTH, Layout.Alignment.ALIGN_NORMAL, 1.1f, 0, false);
                }
            }
            String author = known ? video.getAuthor() : null;
            float height = 44 + (known ? THUMB_HEIGHT + 14 + mTitle.getHeight() + 14 : 0) + (TextUtils.isEmpty(author) ? 0 : 20);

            float x = 28 + (width - WIDTH - 56) * wave(mTime / 95);
            float y = 28 + (HEIGHT - height - 56) * wave(mTime / 71 + 0.3f);
            canvas.save();
            canvas.translate(x, y);
            if (known) {
                if (picture != null) {
                    canvas.drawBitmap(picture, null, new RectF(0, 0, THUMB_WIDTH, THUMB_HEIGHT), mPicturePaint);
                }
                canvas.translate(0, THUMB_HEIGHT + 14);
                mTitle.draw(canvas);
                canvas.translate(0, mTitle.getHeight());
                if (!TextUtils.isEmpty(author)) {
                    canvas.drawText(TextUtils.ellipsize(author, mAuthorPaint, WIDTH, TextUtils.TruncateAt.END).toString(), 0, 16, mAuthorPaint);
                    canvas.translate(0, 20);
                }
                canvas.translate(0, 14);
            }
            canvas.drawText(DateFormat.getTimeFormat(context).format(new Date()), 0, 34, mClockPaint);
            canvas.restore();
        }

        /** Back and forth between 0 and 1 */
        private float wave(float turns) {
            return (float) (0.5 + 0.5 * Math.sin((turns + mStart) * 2 * Math.PI));
        }
    }

    /** Goes from edge to edge, like DVD players used to. A corner is worth waiting for. */
    static class Bounce extends Saver {
        private static final float LOGO_WIDTH = 176;
        private static final float LOGO_HEIGHT = 146;
        private static final float CORNER = 5;
        private static final float PARTY_SECONDS = 2.6f;
        private final boolean mPictureWanted;
        private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Path mPiece = triangle(-7, -8, 9, 0, -7, 8);
        private final Paint mEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap mLogo;
        float x = -1;
        float y;
        // Not quite the same, or it would go round in the same circle forever
        float speedX = 97;
        float speedY = 83;
        int color;
        int corners;
        private float mParty = PARTY_SECONDS;
        private float mPartyX;
        private float mPartyY;

        Bounce(Context context, boolean picture) {
            super(context);
            mPictureWanted = picture;
            color = random.nextInt(COLORS.length);
            mEdge.setStyle(Paint.Style.STROKE);
            mEdge.setStrokeWidth(1.5f);
            mEdge.setColor(0x55FFFFFF);
        }

        @Override
        boolean wantsPicture() {
            return mPictureWanted;
        }

        private boolean isPicture() {
            return mPictureWanted && picture != null;
        }

        float itemWidth() {
            return isPicture() ? THUMB_WIDTH : LOGO_WIDTH;
        }

        float itemHeight() {
            return isPicture() ? THUMB_HEIGHT : LOGO_HEIGHT;
        }

        @Override
        void onSize() {
            mLogo = null;
        }

        void move(float seconds) {
            float maxX = Math.max(1, width - itemWidth());
            float maxY = Math.max(1, HEIGHT - itemHeight());
            if (x < 0) {
                x = random.nextFloat() * maxX;
                y = random.nextFloat() * maxY;
                speedX *= random.nextBoolean() ? 1 : -1;
                speedY *= random.nextBoolean() ? 1 : -1;
            }
            x += speedX * seconds;
            y += speedY * seconds;
            boolean side = x <= 0 || x >= maxX;
            boolean end = y <= 0 || y >= maxY;
            if (side) {
                speedX = Math.abs(speedX) * (x <= 0 ? 1 : -1);
                x = Math.max(0, Math.min(maxX, x));
            }
            if (end) {
                speedY = Math.abs(speedY) * (y <= 0 ? 1 : -1);
                y = Math.max(0, Math.min(maxY, y));
            }
            mParty += seconds;
            if (!side && !end) {
                return;
            }
            color = (color + 1 + random.nextInt(COLORS.length - 1)) % COLORS.length; // never the same again
            mLogo = null;
            boolean corner = (x <= CORNER || x >= maxX - CORNER) && (y <= CORNER || y >= maxY - CORNER);
            if (corner && mParty > 0.5f) {
                corners++;
                mParty = 0;
                mPartyX = x <= CORNER ? 0 : width;
                mPartyY = y <= CORNER ? 0 : HEIGHT;
            }
        }

        @Override
        void draw(Canvas canvas, float seconds) {
            move(seconds);
            if (mParty < PARTY_SECONDS) {
                drawParty(canvas);
            }
            mPaint.setAlpha(255);
            RectF place = new RectF(x, y, x + itemWidth(), y + itemHeight());
            if (isPicture()) {
                canvas.drawBitmap(picture, null, place, mPaint);
                canvas.drawRoundRect(place, 14, 14, mEdge); // or dark pictures would seem to turn too early
                return;
            }
            if (mLogo == null) {
                mLogo = drawLogo(COLORS[color]);
            }
            canvas.drawBitmap(mLogo, null, place, mPaint);
        }

        private Bitmap drawLogo(int logoColor) {
            Bitmap result = bitmap(LOGO_WIDTH, LOGO_HEIGHT);
            Canvas canvas = new Canvas(result);
            canvas.scale(density, density);
            canvas.save();
            canvas.translate(LOGO_WIDTH / 2, 0);
            canvas.scale(0.6f, 0.6f);
            canvas.translate(-151, -71); // a bit to the right, like in the icon
            drawMark(canvas, logoColor);
            canvas.restore();
            TextPaint text = textPaint(30, true, logoColor);
            String name = context.getString(R.string.app_name);
            text.setTextSize(30 * Math.min(1.1f, (LOGO_WIDTH - 2) / text.measureText(name)));
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(name, LOGO_WIDTH / 2, LOGO_HEIGHT - 6, text);
            return result;
        }

        private void drawParty(Canvas canvas) {
            Random pieces = new Random(corners);
            float fade = 1 - mParty / PARTY_SECONDS;
            for (int i = 0; i < 46; i++) {
                float angle = pieces.nextFloat() * (float) Math.PI / 2;
                float distance = (150 + pieces.nextFloat() * 420) * (1 - fade * fade * fade);
                float px = mPartyX + (mPartyX > 0 ? -1 : 1) * (float) Math.cos(angle) * distance;
                float py = mPartyY + (mPartyY > 0 ? -1 : 1) * (float) Math.sin(angle) * distance + 45 * mParty * mParty;
                mPaint.setColor(COLORS[pieces.nextInt(COLORS.length)]);
                mPaint.setAlpha(Math.round(255 * fade));
                canvas.save();
                canvas.translate(px, py);
                canvas.rotate(pieces.nextFloat() * 360 + mParty * 200 * (pieces.nextFloat() - 0.5f));
                canvas.drawPath(mPiece, mPaint);
                canvas.restore();
            }
        }
    }

    /** Rows of pictures from home, passing by at a slant */
    static class Wall extends Saver {
        private static final float GAP = 14;
        private static final float SPEED = 13;
        private static final int ROWS = 6;
        private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private float mWay = random.nextFloat() * 2_000;
        private float mShown;

        Wall(Context context) {
            super(context);
        }

        @Override
        boolean wantsWall() {
            return true;
        }

        @Override
        void draw(Canvas canvas, float seconds) {
            mWay += seconds * SPEED;
            if (pictures.isEmpty()) {
                return;
            }
            mShown = Math.min(1, mShown + seconds / 2);
            mPaint.setAlpha(Math.round(165 * mShown));
            float step = WALL_WIDTH + GAP;
            canvas.save();
            canvas.translate(width / 2, HEIGHT / 2);
            canvas.rotate(-9);
            float reach = width / 2 + 60;
            for (int row = 0; row < ROWS; row++) {
                float top = (row - ROWS / 2f) * (WALL_HEIGHT + GAP);
                float way = (row % 2 == 0 ? mWay : -mWay) + row * 97;
                for (int i = (int) Math.floor((way - reach) / step); i * step - way < reach; i++) {
                    float left = i * step - way;
                    // Neighbors differ as long as there are a few to choose from
                    int index = ((i + row * 7) % pictures.size() + pictures.size()) % pictures.size();
                    canvas.drawBitmap(pictures.get(index), null, new RectF(left, top, left + WALL_WIDTH, top + WALL_HEIGHT), mPaint);
                }
            }
            canvas.restore();
        }
    }

    /** The sky outside, with the sun or the moon about where it is, and a clock */
    static class Sky extends Saver {
        // By the height of the sun, in degrees: the top of the sky, the bottom, and the hills
        private static final float[] HEIGHTS = {-16, -7, -1, 5, 18};
        private static final int[] TOPS = {0xFF04050D, 0xFF0D1433, 0xFF243463, 0xFF2D5588, 0xFF1C5C99};
        private static final int[] BOTTOMS = {0xFF10183A, 0xFF4A335F, 0xFFD9754A, 0xFFDDAA74, 0xFF77AFD3};
        private static final int[] HILLS = {0xFF05070F, 0xFF0A0D1E, 0xFF1D1A30, 0xFF22364A, 0xFF1F4A50};
        private static final float HORIZON = 0.8f;
        private static final double MOON_DAYS = 29.530588853;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mSkyPaint = new Paint();
        private final TextPaint mClock = textPaint(86, true, TEXT);
        private final TextPaint mDate = textPaint(20, false, TEXT);
        private final FlexDay.Place mPlace;
        private final float[] mStars = new float[110 * 3];
        private Path mFar;
        private Path mNear;
        private Date[] mTimes;
        private long mTimesDay = -1;
        private long mPaintedMs = -1;
        private double mSunHeight;
        private float mTime;
        /** For looking at other times of day */
        long nowMs;

        Sky(Context context) {
            super(context);
            FlexDay.Place place = new FlexPrefs(context).getPlace();
            mPlace = place != null ? place : FlexDay.guessPlace(context);
            Random stars = new Random(7);
            for (int i = 0; i < mStars.length; i++) {
                mStars[i] = stars.nextFloat();
            }
        }

        @Override
        void onSize() {
            mFar = hills(0.80f, 0.045f, 1.3f, 0.4f);
            mNear = hills(0.87f, 0.05f, 0.9f, 2.6f);
            mPaintedMs = -1;
        }

        private Path hills(float base, float size, float waves, float shift) {
            Path result = new Path();
            result.moveTo(-40, HEIGHT + 40);
            for (float x = -40; x <= width + 40; x += 8) {
                double turn = x / width * 2 * Math.PI * waves + shift;
                result.lineTo(x, (float) (HEIGHT * (base - size * (Math.sin(turn) + 0.4 * Math.sin(turn * 2.3 + 1)))));
            }
            result.lineTo(width + 40, HEIGHT + 40);
            result.close();
            return result;
        }

        private void look(long now) {
            mPaintedMs = now;
            Calendar day = Calendar.getInstance();
            day.setTimeInMillis(now);
            int today = day.get(Calendar.DAY_OF_YEAR);
            if (mPlace != null) {
                mSunHeight = FlexDay.sunHeight(mPlace.latitude, mPlace.longitude, now);
                if (mTimesDay != today) {
                    mTimesDay = today;
                    mTimes = FlexDay.sunTimes(mPlace, now);
                }
            } else { // six to six
                double hour = day.get(Calendar.HOUR_OF_DAY) + day.get(Calendar.MINUTE) / 60d;
                mSunHeight = 50 * Math.sin((hour - 6) / 12 * Math.PI);
            }
            mSkyPaint.setShader(new LinearGradient(0, 0, 0, HEIGHT * (HORIZON + 0.05f), at(TOPS), at(BOTTOMS), Shader.TileMode.CLAMP));
        }

        private int at(int[] colors) {
            if (mSunHeight <= HEIGHTS[0]) {
                return colors[0];
            }
            for (int i = 1; i < HEIGHTS.length; i++) {
                if (mSunHeight < HEIGHTS[i]) {
                    return mix(colors[i - 1], colors[i], (float) (mSunHeight - HEIGHTS[i - 1]) / (HEIGHTS[i] - HEIGHTS[i - 1]));
                }
            }
            return colors[colors.length - 1];
        }

        /** How much of the day, or of the night, is over */
        private float progress(long now, boolean up) {
            if (mTimes == null || mTimes[0].after(mTimes[1])) {
                return 0.5f;
            }
            long rise = mTimes[0].getTime();
            long set = mTimes[1].getTime();
            long whole = up ? set - rise : DateUtils.DAY_IN_MILLIS - (set - rise);
            long part = now - (up ? rise : now >= set ? set : set - DateUtils.DAY_IN_MILLIS);
            return Math.max(0, Math.min(1, part / (float) whole));
        }

        @Override
        void draw(Canvas canvas, float seconds) {
            mTime += seconds;
            long now = nowMs > 0 ? nowMs : System.currentTimeMillis();
            if (mPaintedMs < 0 || Math.abs(now - mPaintedMs) > 20_000) {
                look(now);
            }
            canvas.drawRect(0, 0, width, HEIGHT, mSkyPaint);
            drawStars(canvas);

            boolean up = mSunHeight > -0.833;
            float progress = progress(now, up);
            float x = width * (0.54f + 0.4f * progress); // clear of the clock
            float y = HEIGHT * (HORIZON + 0.02f - (up ? 0.62f : 0.56f) * (float) Math.sin(Math.PI * progress));
            if (up) {
                drawSun(canvas, x, y);
            } else {
                drawMoon(canvas, x, y, now);
            }

            // Everything that stays put sways a little, or it would wear the screen
            float sway = 12 * (float) Math.sin(mTime / 60);
            mPaint.setShader(null);
            canvas.save();
            canvas.translate(sway, 0);
            mPaint.setColor(mix(at(HILLS), at(BOTTOMS), 0.28f));
            canvas.drawPath(mFar, mPaint);
            canvas.translate(-2 * sway, 0);
            mPaint.setColor(at(HILLS));
            canvas.drawPath(mNear, mPaint);
            canvas.restore();

            String time = DateFormat.getTimeFormat(context).format(new Date(now));
            float left = 56 + 16 * (1 + (float) Math.sin(mTime / 83));
            float bottom = 128 + 14 * (float) Math.sin(mTime / 47);
            mClock.setAlpha(225);
            mDate.setAlpha(190);
            canvas.drawText(time, left, bottom, mClock);
            canvas.drawText(DateUtils.formatDateTime(context, now, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE
                    | DateUtils.FORMAT_NO_YEAR), left + 4, bottom + 32, mDate);
        }

        private void drawStars(Canvas canvas) {
            float dark = Math.min(1, (float) (-3 - mSunHeight) / 10);
            if (dark <= 0) {
                return;
            }
            mPaint.setShader(null);
            mPaint.setColor(0xFFFFFFFF);
            for (int i = 0; i < mStars.length; i += 3) {
                float twinkle = 0.65f + 0.35f * (float) Math.sin(mTime * (0.5f + mStars[i + 2]) + i);
                mPaint.setAlpha(Math.round(200 * dark * twinkle * (1 - mStars[i + 1] * 0.6f)));
                canvas.drawCircle(mStars[i] * width, mStars[i + 1] * HEIGHT * HORIZON, 0.6f + mStars[i + 2] * 0.9f, mPaint);
            }
        }

        private void drawSun(Canvas canvas, float x, float y) {
            int sun = mix(0xFFFF8A4A, 0xFFFFE9B0, (float) mSunHeight / 14);
            mPaint.setShader(new RadialGradient(x, y, 150, new int[]{sun & 0x66FFFFFF, sun & 0x22FFFFFF, sun & 0x00FFFFFF},
                    new float[]{0.1f, 0.4f, 1}, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, 150, mPaint);
            mPaint.setShader(null);
            mPaint.setColor(sun);
            canvas.drawCircle(x, y, 26, mPaint);
        }

        private void drawMoon(Canvas canvas, float x, float y, long now) {
            float radius = 24;
            // 0 is a new moon, a half a full one. Counted from the new moon of January 6, 2000.
            double phase = moonPhase(now);
            mPaint.setShader(new RadialGradient(x, y, 90, 0x22DDE6FF, 0x00DDE6FF, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, 90, mPaint);
            mPaint.setShader(null);
            mPaint.setColor(0x18DDE6FF);
            canvas.drawCircle(x, y, radius, mPaint);
            // The lit part: half of the edge, and back along the shadow's edge
            Path lit = new Path();
            boolean growing = phase < 0.5; // lit on the right
            RectF disc = new RectF(x - radius, y - radius, x + radius, y + radius);
            lit.arcTo(disc, -90, growing ? 180 : -180);
            float inner = radius * (float) Math.cos(phase * 2 * Math.PI) * (growing ? 1 : -1);
            RectF shadow = new RectF(x - Math.abs(inner), y - radius, x + Math.abs(inner), y + radius);
            lit.arcTo(shadow, 90, inner > 0 ? -180 : 180);
            lit.close();
            mPaint.setColor(0xFFE8ECF7);
            canvas.drawPath(lit, mPaint);
        }

        static double moonPhase(long timeMs) {
            double moons = (timeMs - 947_182_440_000L) / (double) DateUtils.DAY_IN_MILLIS / MOON_DAYS;
            return moons - Math.floor(moons);
        }
    }

    /** Play symbols coming towards you */
    static class Warp extends Saver {
        private static final int COUNT = 120;
        private static final float NEAR = 0.06f;
        private static final int SIZE = 56;
        private static final int[] TINTS = {0xFFFFFFFF, 0xFFF7D9D7, 0xFFFF3347};
        private final float[] mX = new float[COUNT];
        private final float[] mY = new float[COUNT];
        private final float[] mAway = new float[COUNT];
        private final Bitmap[] mMarks = new Bitmap[TINTS.length];
        private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private float mTime;

        Warp(Context context) {
            super(context);
            for (int i = 0; i < COUNT; i++) {
                place(i);
                mAway[i] = NEAR + random.nextFloat() * (1 - NEAR);
            }
        }

        private void place(int i) {
            do { // none straight ahead, where it would only grow
                mX[i] = random.nextFloat() * 2 - 1;
                mY[i] = random.nextFloat() * 2 - 1;
            } while (Math.abs(mX[i]) < 0.1f && Math.abs(mY[i]) < 0.14f);
            mAway[i] = 1;
        }

        @Override
        void onSize() {
            for (int i = 0; i < TINTS.length; i++) {
                mMarks[i] = bitmap(SIZE, SIZE);
                Canvas canvas = new Canvas(mMarks[i]);
                canvas.scale(density * SIZE / 184, density * SIZE / 184);
                canvas.translate(-69, -68);
                drawMark(canvas, TINTS[i]);
            }
        }

        @Override
        void draw(Canvas canvas, float seconds) {
            mTime += seconds;
            // The far point wanders, so that no spot stays the same
            float centerX = width / 2 + width * 0.12f * (float) Math.sin(mTime / 23);
            float centerY = HEIGHT / 2 + HEIGHT * 0.1f * (float) Math.sin(mTime / 17);
            for (int i = 0; i < COUNT; i++) {
                mAway[i] -= seconds * 0.11f;
                float x = centerX + mX[i] * width * 0.42f / mAway[i];
                float y = centerY + mY[i] * HEIGHT * 0.42f / mAway[i];
                float size = 6.5f / mAway[i];
                if (mAway[i] < NEAR || x < -size || x > width + size || y < -size || y > HEIGHT + size) {
                    place(i);
                    continue;
                }
                mPaint.setAlpha(Math.round(235 * Math.min(1, (1 - mAway[i]) * 2.2f)));
                Bitmap mark = mMarks[i % 5 == 0 ? 2 : i % 2];
                canvas.drawBitmap(mark, null, new RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), mPaint);
            }
        }
    }
}
