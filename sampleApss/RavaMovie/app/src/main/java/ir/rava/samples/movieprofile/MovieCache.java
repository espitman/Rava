package ir.rava.samples.movieprofile;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

final class MovieCache extends SQLiteOpenHelper {
    private static final String DATABASE = "rava_movie.db";
    private static final int VERSION = 1;
    private static final long MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    MovieCache(Context context) {
        super(context, DATABASE, null, VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE movies ("
                + "id INTEGER PRIMARY KEY, "
                + "details_json TEXT NOT NULL, "
                + "reviews_json TEXT NOT NULL, "
                + "translation_json TEXT, "
                + "updated_at INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS movies");
        onCreate(db);
    }

    MovieData getFresh(int movieId) {
        return get(movieId, true);
    }

    MovieData getAny(int movieId) {
        return get(movieId, false);
    }

    private MovieData get(int movieId, boolean requireFresh) {
        try (Cursor cursor = getReadableDatabase().query("movies",
                new String[]{"details_json", "reviews_json", "translation_json", "updated_at"},
                "id=?", new String[]{String.valueOf(movieId)}, null, null, null)) {
            if (!cursor.moveToFirst()) return null;
            long updatedAt = cursor.getLong(3);
            if (requireFresh && System.currentTimeMillis() - updatedAt > MAX_AGE_MS) return null;
            MovieData movie = new MovieData(new JSONObject(cursor.getString(0)),
                    new JSONObject(cursor.getString(1)));
            String translation = cursor.getString(2);
            if (translation != null && !translation.isEmpty()) {
                try {
                    RavaMovieEnricher.apply(movie, translation);
                } catch (Exception ignored) {}
            }
            return movie;
        } catch (Exception ignored) {
            return null;
        }
    }

    void putSource(int movieId, JSONObject details, JSONObject reviews) {
        ContentValues values = new ContentValues();
        values.put("id", movieId);
        values.put("details_json", details.toString());
        values.put("reviews_json", reviews.toString());
        values.putNull("translation_json");
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                "movies", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        getWritableDatabase().update("movies", values,
                "id=?", new String[]{String.valueOf(movieId)});
    }

    void putTranslation(MovieData movie) {
        ContentValues values = new ContentValues();
        values.put("translation_json", movie.translationJson());
        getWritableDatabase().update("movies", values,
                "id=?", new String[]{String.valueOf(movie.id)});
    }
}
