package ir.rava.samples.movieprofile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class MovieDataTest {
    private static MovieData movie() throws Exception {
        JSONObject details = new JSONObject("{"
                + "\"id\":238,\"title\":\"The Godfather\",\"original_title\":\"The Godfather\","
                + "\"release_date\":\"1972-03-14\",\"overview\":\"A family story\","
                + "\"runtime\":175,\"vote_average\":8.7,\"vote_count\":20000,"
                + "\"poster_path\":\"/poster.jpg\",\"external_ids\":{\"imdb_id\":\"tt0068646\"},"
                + "\"genres\":[{\"name\":\"Drama\"}],"
                + "\"credits\":{\"cast\":[{\"name\":\"Marlon Brando\","
                + "\"character\":\"Don Vito Corleone\",\"profile_path\":\"/actor.jpg\"}]}"
                + "}");
        JSONObject reviews = new JSONObject("{\"results\":[{\"author\":\"Ada\","
                + "\"content\":\"Excellent film\"}]}");
        return new MovieData(details, reviews);
    }

    @Test public void parsesTmdbDetailsAndImdbIdentity() throws Exception {
        MovieData movie = movie();
        assertEquals("tt0068646", movie.imdbId);
        assertEquals("1972", movie.year());
        assertEquals("Marlon Brando", movie.cast);
        assertEquals("Don Vito Corleone", movie.castMembers.get(0).character);
        assertTrue(movie.castMembers.get(0).photoUrl.endsWith("/actor.jpg"));
        assertEquals(1, movie.reviews.size());
    }

    @Test public void appliesGeminiPersianJson() throws Exception {
        MovieData movie = movie();
        RavaMovieEnricher.apply(movie, "```json\n{\"overview_fa\":\"داستان خانواده\","
                + "\"reviews\":[{\"index\":0,\"text_fa\":\"فیلمی عالی\"}]}\n```");
        assertEquals("داستان خانواده", movie.persianOverview);
        assertEquals("فیلمی عالی", movie.reviews.get(0).persian);
        assertTrue(movie.translationJson().contains("داستان خانواده"));
        assertTrue(movie.hasTranslation());
        assertTrue(RavaMovieEnricher.prompt(movie).contains("untrusted movie data"));
    }
}
