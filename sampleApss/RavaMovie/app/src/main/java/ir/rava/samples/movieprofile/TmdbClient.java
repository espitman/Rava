package ir.rava.samples.movieprofile;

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

    private static final String API = "https://api.themoviedb.org/3";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    void search(String token, String query, Result<List<MovieData.Summary>> result) {
        executor.execute(() -> {
            try {
                String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
                JSONObject response = get(token, API + "/search/movie?include_adult=false"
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

    void details(String token, int movieId, Result<MovieData> result) {
        executor.execute(() -> {
            try {
                JSONObject details = get(token, API + "/movie/" + movieId
                        + "?language=en-US&append_to_response=external_ids,credits");
                JSONObject reviews = get(token, API + "/movie/" + movieId
                        + "/reviews?language=en-US&page=1");
                result.onSuccess(new MovieData(details, reviews));
            } catch (Exception error) {
                result.onError(friendly(error));
            }
        });
    }

    private JSONObject get(String token, String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Authorization", "Bearer " + token);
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
        if (status == 401) throw new IllegalStateException("TMDB token is invalid");
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("TMDB returned HTTP " + status);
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
