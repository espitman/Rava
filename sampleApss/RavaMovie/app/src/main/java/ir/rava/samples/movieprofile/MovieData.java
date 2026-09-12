package ir.rava.samples.movieprofile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class MovieData {
    static final String IMAGE_BASE =
            "https://sibitv-tmdb-gateway.sibitv-tmdb-gateway.workers.dev/t/p/w780";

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
        final String critic;
        final String outlet;
        final String original;
        final String fullText;
        final String sourceUrl;
        String readerTitle;
        String readerByline;
        String readerText;
        String readerPersian;
        String persian;
        String persianFull;

        Review(String critic, String outlet, String original, String fullText, String sourceUrl) {
            this.critic = critic;
            this.outlet = outlet;
            this.original = original;
            this.fullText = fullText.isEmpty() ? original : fullText;
            this.sourceUrl = sourceUrl;
        }
    }

    static final class ArticleSource {
        final String url;
        final String html;

        ArticleSource(String url, String html) {
            this.url = url;
            this.html = html;
        }
    }

    static final class CriticismSource {
        final String title;
        final String url;
        final String html;

        CriticismSource(String title, String url, String html) {
            this.title = title;
            this.url = url;
            this.html = html;
        }
    }

    static final class CastMember {
        final String name;
        final String character;
        final String photoUrl;

        CastMember(JSONObject value) {
            name = value.optString("name");
            character = value.optString("character");
            String path = value.optString("profile_path");
            photoUrl = path.isEmpty() || "null".equals(path) ? null : IMAGE_BASE + path;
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
    final List<CastMember> castMembers;
    final int runtime;
    final double rating;
    final int votes;
    final List<Review> reviews;
    boolean criticsLoaded;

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
        castMembers = parseCast(credits == null ? null : credits.optJSONArray("cast"));
        criticsLoaded = reviewResponse != null && reviewResponse.optBoolean("searched", false)
                && reviewResponse.optInt("version", 0) >= 3;
        reviews = parseReviews(reviewResponse == null ? null : reviewResponse.optJSONArray("results"));
    }

    String year() {
        return releaseDate.length() >= 4 ? releaseDate.substring(0, 4) : "—";
    }

    String facts() {
        String duration = runtime > 0 ? runtime + " min" : "Runtime unavailable";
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
        return String.join(" · ", names);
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
            Review review = new Review(item.optString("critic", "Unknown critic"),
                    item.optString("outlet", "Published review"), content,
                    item.optString("full_text", content),
                    item.optString("source_url"));
            review.readerTitle = item.optString("reader_title");
            review.readerByline = item.optString("reader_byline");
            review.readerText = item.optString("reader_text");
            result.add(review);
        }
        return result;
    }

    private static List<CastMember> parseCast(JSONArray values) {
        List<CastMember> result = new ArrayList<>();
        if (values == null) return result;
        for (int index = 0; index < values.length() && result.size() < 12; index++) {
            JSONObject item = values.optJSONObject(index);
            if (item != null && !item.optString("name").isEmpty()) {
                result.add(new CastMember(item));
            }
        }
        return result;
    }

    boolean hasTranslation() {
        if (!overview.isEmpty() && (persianOverview == null || persianOverview.isEmpty())) {
            return false;
        }
        for (Review review : reviews) {
            if (review.persian == null || review.persian.isEmpty()
                    || review.persianFull == null || review.persianFull.isEmpty()) return false;
        }
        return !overview.isEmpty() || !reviews.isEmpty();
    }

    void restoreSavedContent(MovieData saved) {
        if (saved == null) return;
        if (saved.persianOverview != null && !saved.persianOverview.isEmpty()) {
            persianOverview = saved.persianOverview;
        }
        for (Review review : reviews) {
            Review previous = matchingReview(saved.reviews, review);
            if (previous == null) continue;
            review.persian = previous.persian;
            review.persianFull = previous.persianFull;
            review.readerTitle = previous.readerTitle;
            review.readerByline = previous.readerByline;
            review.readerText = previous.readerText;
            review.readerPersian = previous.readerPersian;
        }
    }

    private static Review matchingReview(List<Review> candidates, Review target) {
        if (target.sourceUrl != null && !target.sourceUrl.isEmpty()) {
            for (Review candidate : candidates) {
                if (target.sourceUrl.equals(candidate.sourceUrl)) return candidate;
            }
        }
        for (Review candidate : candidates) {
            if (target.critic.equalsIgnoreCase(candidate.critic)
                    && target.outlet.equalsIgnoreCase(candidate.outlet)) return candidate;
        }
        return null;
    }

    String criticsJson() {
        JSONObject value = new JSONObject();
        JSONArray items = new JSONArray();
        try {
            value.put("searched", criticsLoaded);
            value.put("version", 3);
            for (Review review : reviews) {
                items.put(new JSONObject()
                        .put("critic", review.critic)
                        .put("outlet", review.outlet)
                        .put("content", review.original)
                        .put("full_text", review.fullText)
                        .put("reader_title", review.readerTitle == null ? "" : review.readerTitle)
                        .put("reader_byline", review.readerByline == null ? "" : review.readerByline)
                        .put("reader_text", review.readerText == null ? "" : review.readerText)
                        .put("source_url", review.sourceUrl));
            }
            value.put("results", items);
        } catch (Exception ignored) {}
        return value.toString();
    }

    String translationJson() {
        JSONObject value = new JSONObject();
        JSONArray translated = new JSONArray();
        try {
            value.put("overview_fa", persianOverview == null ? "" : persianOverview);
            for (int index = 0; index < reviews.size(); index++) {
                translated.put(new JSONObject().put("index", index)
                        .put("text_fa", reviews.get(index).persian == null
                                ? "" : reviews.get(index).persian)
                        .put("full_text_fa", reviews.get(index).persianFull == null
                                ? "" : reviews.get(index).persianFull)
                        .put("reader_fa", reviews.get(index).readerPersian == null
                                ? "" : reviews.get(index).readerPersian));
            }
            value.put("reviews", translated);
        } catch (Exception ignored) {}
        return value.toString();
    }
}
