package ir.rava.samples.movieprofile;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class TmdbClient implements AutoCloseable {
    interface Result<T> {
        void onSuccess(T value);
        void onError(String error);
    }

    private static final String API =
            "https://sibitv-tmdb-gateway.sibitv-tmdb-gateway.workers.dev/3";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MovieCache cache;

    TmdbClient(Context context) {
        cache = new MovieCache(context.getApplicationContext());
    }

    void search(String query, Result<List<MovieData.Summary>> result) {
        executor.execute(() -> {
            try {
                String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
                JSONObject response = get(API + "/search/movie?include_adult=false"
                        + "&language=en-US&page=1&query=" + encoded);
                JSONArray values = response.optJSONArray("results");
                List<MovieData.Summary> movies = new ArrayList<>();
                if (values != null) {
                    for (int index = 0; index < values.length() && movies.size() < 8; index++) {
                        JSONObject value = values.optJSONObject(index);
                        if (value != null) movies.add(new MovieData.Summary(value));
                    }
                }
                result.onSuccess(movies);
            } catch (Exception error) {
                result.onError(friendly(error));
            }
        });
    }

    void details(int movieId, Result<MovieData> result) {
        executor.execute(() -> {
            MovieData cached = cache.getFresh(movieId);
            if (cached != null) {
                result.onSuccess(cached);
                return;
            }
            MovieData stale = cache.getAny(movieId);
            try {
                JSONObject details = get(API + "/movie/" + movieId
                        + "?language=en-US&append_to_response=external_ids,credits");
                MovieData movie = new MovieData(details, null);
                cache.putSource(movieId, details);
                result.onSuccess(movie);
            } catch (Exception error) {
                if (stale != null) result.onSuccess(stale);
                else result.onError(friendly(error));
            }
        });
    }

    void saveTranslation(MovieData movie) {
        executor.execute(() -> cache.putTranslation(movie));
    }

    void saveCritics(MovieData movie) {
        executor.execute(() -> cache.putCritics(movie));
    }

    void savedMovies(Result<List<MovieData>> result) {
        executor.execute(() -> result.onSuccess(cache.list()));
    }

    void criticismSource(MovieData movie, Result<MovieData.CriticismSource> result) {
        executor.execute(() -> {
            try {
                String query = "intitle:\"" + movie.title + "\" " + movie.year() + " film";
                String searchUrl = "https://en.wikipedia.org/w/api.php?action=query"
                        + "&list=search&srnamespace=0&srlimit=5&format=json&formatversion=2"
                        + "&srsearch=" + URLEncoder.encode(query, StandardCharsets.UTF_8.name());
                JSONArray matches = getPublic(searchUrl).optJSONObject("query")
                        .optJSONArray("search");
                if (matches == null || matches.length() == 0) {
                    throw new IllegalStateException("No criticism source was found");
                }
                String page = matches.getJSONObject(0).getString("title");
                String sectionsUrl = "https://en.wikipedia.org/w/api.php?action=parse"
                        + "&prop=sections&format=json&formatversion=2&page="
                        + URLEncoder.encode(page, StandardCharsets.UTF_8.name());
                JSONArray sections = getPublic(sectionsUrl).getJSONObject("parse")
                        .getJSONArray("sections");
                String section = findCriticismSection(sections);
                if (section == null) {
                    throw new IllegalStateException("No professional criticism section was found");
                }
                String textUrl = "https://en.wikipedia.org/w/api.php?action=parse"
                        + "&prop=text&format=json&formatversion=2&page="
                        + URLEncoder.encode(page, StandardCharsets.UTF_8.name())
                        + "&section=" + URLEncoder.encode(section, StandardCharsets.UTF_8.name());
                String html = getPublic(textUrl).getJSONObject("parse").getString("text");
                if (html.length() > 70_000) html = html.substring(0, 70_000);
                String articleUrl = "https://en.wikipedia.org/wiki/"
                        + URLEncoder.encode(page.replace(' ', '_'), StandardCharsets.UTF_8.name())
                                .replace("+", "%20");
                result.onSuccess(new MovieData.CriticismSource(page, articleUrl, html));
            } catch (Exception error) {
                result.onError(friendly(error));
            }
        });
    }

    private static String findCriticismSection(JSONArray sections) {
        String reception = null;
        for (int index = 0; index < sections.length(); index++) {
            JSONObject item = sections.optJSONObject(index);
            if (item == null) continue;
            String name = item.optString("line").toLowerCase();
            if (name.contains("critical response") || name.contains("critical reception")
                    || name.equals("reviews")) return item.optString("index");
            if (name.equals("reception")) reception = item.optString("index");
        }
        return reception;
    }

    private JSONObject get(String address) throws Exception {
        if (BuildConfig.TMDB_API_KEY.isEmpty()) {
            throw new IllegalStateException("This build is missing its TMDB gateway credential");
        }
        String separator = address.contains("?") ? "&" : "?";
        HttpURLConnection connection = (HttpURLConnection) new URL(address + separator
                + "api_key=" + URLEncoder.encode(BuildConfig.TMDB_API_KEY,
                StandardCharsets.UTF_8.name())).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("accept", "application/json");
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(25_000);
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
        } finally {
            connection.disconnect();
        }
        if (status == 401) throw new IllegalStateException(
                "The Sibi TV TMDB gateway rejected this build credential");
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("TMDB returned HTTP " + status);
        }
        return new JSONObject(body.toString());
    }

    private JSONObject getPublic(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("accept", "application/json");
        connection.setRequestProperty("User-Agent", "RavaMovie/0.3 (personal Android app)");
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(25_000);
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
        } finally {
            connection.disconnect();
        }
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("Criticism source returned HTTP " + status);
        }
        return new JSONObject(body.toString());
    }

    private static String friendly(Exception error) {
        String message = error.getMessage();
        return message == null || message.isBlank()
                ? "Could not contact TMDB" : message;
    }

    @Override public void close() {
        executor.shutdownNow();
    }
}
