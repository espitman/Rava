package ir.rava.samples.movieprofile;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class MovieCache extends SQLiteOpenHelper {
    private static final String DATABASE = "rava_movie.db";
    private static final int VERSION = 2;
    private static final long MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    MovieCache(Context context) {
        super(context, DATABASE, null, VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE movies ("
                + "id INTEGER PRIMARY KEY, "
                + "details_json TEXT NOT NULL, "
                + "reviews_json TEXT NOT NULL, "
                + "critics_json TEXT NOT NULL, "
                + "translation_json TEXT, "
                + "updated_at INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE movies ADD COLUMN critics_json TEXT NOT NULL "
                    + "DEFAULT '{\"searched\":false,\"results\":[]}'");
        }
    }

    MovieData getFresh(int movieId) {
        return get(movieId, true);
    }

    MovieData getAny(int movieId) {
        return get(movieId, false);
    }

    List<MovieData> list() {
        List<MovieData> movies = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("movies",
                new String[]{"details_json", "critics_json", "translation_json", "updated_at"},
                null, null, null, null, "updated_at DESC")) {
            while (cursor.moveToNext()) {
                MovieData movie = decode(cursor);
                if (movie != null) movies.add(movie);
            }
        } catch (Exception ignored) {}
        return movies;
    }

    private MovieData get(int movieId, boolean requireFresh) {
        try (Cursor cursor = getReadableDatabase().query("movies",
                new String[]{"details_json", "critics_json", "translation_json", "updated_at"},
                "id=?", new String[]{String.valueOf(movieId)}, null, null, null)) {
            if (!cursor.moveToFirst()) return null;
            long updatedAt = cursor.getLong(3);
            if (requireFresh && System.currentTimeMillis() - updatedAt > MAX_AGE_MS) return null;
            return decode(cursor);
        } catch (Exception ignored) {
            return null;
        }
    }

    private MovieData decode(Cursor cursor) {
        try {
            MovieData movie = new MovieData(new JSONObject(cursor.getString(0)),
                    new JSONObject(cursor.getString(1)));
            String translation = cursor.getString(2);
            if (translation != null && !translation.isEmpty()) {
                RavaMovieEnricher.apply(movie, translation);
            }
            return movie;
        } catch (Exception ignored) {
            return null;
        }
    }

    void putSource(int movieId, JSONObject details) {
        ContentValues values = new ContentValues();
        values.put("id", movieId);
        values.put("details_json", details.toString());
        values.put("updated_at", System.currentTimeMillis());
        ContentValues inserted = new ContentValues(values);
        inserted.put("reviews_json", "{\"results\":[]}");
        inserted.put("critics_json", "{\"searched\":false,\"results\":[]}");
        getWritableDatabase().insertWithOnConflict("movies", null, inserted,
                SQLiteDatabase.CONFLICT_IGNORE);
        getWritableDatabase().update("movies", values, "id=?",
                new String[]{String.valueOf(movieId)});
    }

    void putCritics(MovieData movie) {
        movie.restoreSavedContent(getAny(movie.id));
        ContentValues values = new ContentValues();
        values.put("critics_json", movie.criticsJson());
        values.put("translation_json", movie.translationJson());
        getWritableDatabase().update("movies", values, "id=?",
                new String[]{String.valueOf(movie.id)});
    }

    void putReader(MovieData movie) {
        ContentValues values = new ContentValues();
        values.put("critics_json", movie.criticsJson());
        getWritableDatabase().update("movies", values, "id=?",
                new String[]{String.valueOf(movie.id)});
    }

    void putTranslation(MovieData movie) {
        ContentValues values = new ContentValues();
        values.put("translation_json", movie.translationJson());
        getWritableDatabase().update("movies", values,
                "id=?", new String[]{String.valueOf(movie.id)});
    }
}
