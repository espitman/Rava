package ir.rava.samples.movieprofile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class MovieData {
    static final String IMAGE_BASE = "https://image.tmdb.org/t/p/w780";

    static final class Summary {
        final int id;
        final String title;
        final String originalTitle;
        final String releaseDate;
        final String overview;
        final String posterUrl;
        final double rating;

        Summary(JSONObject value) {
            id = value.optInt("id");
            title = value.optString("title");
            originalTitle = value.optString("original_title");
            releaseDate = value.optString("release_date");
            overview = value.optString("overview");
            String path = value.optString("poster_path");
            posterUrl = path.isEmpty() || "null".equals(path) ? null : IMAGE_BASE + path;
            rating = value.optDouble("vote_average");
        }

        String year() {
            return releaseDate.length() >= 4 ? releaseDate.substring(0, 4) : "—";
        }
    }

    static final class Review {
        final String author;
        final String original;
        String persian;

        Review(String author, String original) {
            this.author = author;
            this.original = original;
        }
    }

    final int id;
    final String title;
    final String originalTitle;
    final String releaseDate;
    final String overview;
    String persianOverview;
    final String posterUrl;
    final String backdropUrl;
    final String imdbId;
    final String genres;
    final String cast;
    final int runtime;
    final double rating;
    final int votes;
    final List<Review> reviews;

    MovieData(JSONObject details, JSONObject reviewResponse) {
        id = details.optInt("id");
        title = details.optString("title");
        originalTitle = details.optString("original_title");
        releaseDate = details.optString("release_date");
        overview = details.optString("overview");
        runtime = details.optInt("runtime");
        rating = details.optDouble("vote_average");
        votes = details.optInt("vote_count");
        posterUrl = imageUrl(details.optString("poster_path"));
        backdropUrl = imageUrl(details.optString("backdrop_path"));
        imdbId = details.optJSONObject("external_ids") == null ? ""
                : details.optJSONObject("external_ids").optString("imdb_id");
        genres = joinNames(details.optJSONArray("genres"), 5);
        JSONObject credits = details.optJSONObject("credits");
        cast = joinNames(credits == null ? null : credits.optJSONArray("cast"), 8);
        reviews = parseReviews(reviewResponse == null ? null : reviewResponse.optJSONArray("results"));
    }

    String year() {
        return releaseDate.length() >= 4 ? releaseDate.substring(0, 4) : "—";
    }

    String facts() {
        String duration = runtime > 0 ? runtime + " دقیقه" : "مدت نامشخص";
        return String.format(Locale.US, "%s  ·  %s  ·  %.1f/10", year(), duration, rating);
    }

    private static String imageUrl(String path) {
        return path == null || path.isEmpty() || "null".equals(path) ? null : IMAGE_BASE + path;
    }

    private static String joinNames(JSONArray values, int limit) {
        if (values == null) return "";
        List<String> names = new ArrayList<>();
        for (int index = 0; index < Math.min(limit, values.length()); index++) {
            JSONObject item = values.optJSONObject(index);
            if (item != null && !item.optString("name").isEmpty()) {
                names.add(item.optString("name"));
            }
        }
        return String.join("، ", names);
    }

    private static List<Review> parseReviews(JSONArray values) {
        List<Review> result = new ArrayList<>();
        if (values == null) return result;
        for (int index = 0; index < values.length() && result.size() < 3; index++) {
            JSONObject item = values.optJSONObject(index);
            if (item == null) continue;
            String content = item.optString("content").trim();
            if (content.isEmpty()) continue;
            if (content.length() > 1800) content = content.substring(0, 1800) + "…";
            result.add(new Review(item.optString("author", "TMDB user"), content));
        }
        return result;
    }
}
