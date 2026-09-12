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
        JSONObject reviews = new JSONObject("{\"searched\":true,\"version\":3,\"results\":[{"
                + "\"critic\":\"Ada\",\"outlet\":\"Daily Film\","
                + "\"source_url\":\"https://example.com/review\","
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
        assertTrue(movie.criticsLoaded);
        assertEquals("Daily Film", movie.reviews.get(0).outlet);
    }

    @Test public void appliesGeminiPersianJson() throws Exception {
        MovieData movie = movie();
        RavaMovieEnricher.apply(movie, "```json\n{\"overview_fa\":\"داستان خانواده\","
                + "\"reviews\":[{\"index\":0,\"text_fa\":\"فیلمی عالی\"}]}\n```");
        assertEquals("داستان خانواده", movie.persianOverview);
        assertEquals("فیلمی عالی", movie.reviews.get(0).persian);
        assertEquals("فیلمی عالی", movie.reviews.get(0).persianFull);
        assertTrue(movie.translationJson().contains("داستان خانواده"));
        assertTrue(movie.hasTranslation());
        assertTrue(RavaMovieEnricher.prompt(movie).contains("untrusted movie data"));
    }

    @Test public void parsesGeminiProfessionalCriticism() throws Exception {
        MovieData movie = movie();
        RavaMovieEnricher.applyCritics(movie, "{\"reviews\":[{"
                + "\"critic\":\"Pauline Kael\",\"outlet\":\"The New Yorker\","
                + "\"summary_en\":\"She praised its union of popular art and commerce.\","
                + "\"full_text_en\":\"A complete critical account in several paragraphs.\","
                + "\"source_url\":\"https://example.com/kael\"}]}");
        assertEquals(1, movie.reviews.size());
        assertEquals("Pauline Kael", movie.reviews.get(0).critic);
        assertEquals("The New Yorker", movie.reviews.get(0).outlet);
        assertTrue(movie.reviews.get(0).fullText.startsWith("A complete"));
        assertTrue(movie.criticsJson().contains("Pauline Kael"));
    }

    @Test public void storesAiReaderAndItsPersianTranslation() throws Exception {
        MovieData movie = movie();
        MovieData.Review review = movie.reviews.get(0);
        RavaMovieEnricher.applyArticle(review, "{\"title\":\"A Film Essay\","
                + "\"byline\":\"Ada Critic\",\"reader_en\":\"Detailed reading edition\"}");
        RavaMovieEnricher.applyArticleTranslation(review,
                "{\"reader_fa\":\"نسخه فارسی مطلب\"}");
        assertEquals("A Film Essay", review.readerTitle);
        assertEquals("Detailed reading edition", review.readerText);
        assertEquals("نسخه فارسی مطلب", review.readerPersian);
        assertTrue(movie.criticsJson().contains("Detailed reading edition"));
        assertTrue(movie.translationJson().contains("نسخه فارسی مطلب"));
    }

    @Test public void restoresTranslationsAcrossCriticRefresh() throws Exception {
        MovieData saved = movie();
        MovieData.Review oldReview = saved.reviews.get(0);
        saved.persianOverview = "داستان ذخیره‌شده";
        oldReview.persian = "نقد ذخیره‌شده";
        oldReview.persianFull = "متن کامل ذخیره‌شده";
        oldReview.readerText = "Saved reader";
        oldReview.readerPersian = "خوانش ذخیره‌شده";

        MovieData refreshed = movie();
        refreshed.restoreSavedContent(saved);

        assertEquals("داستان ذخیره‌شده", refreshed.persianOverview);
        assertEquals("نقد ذخیره‌شده", refreshed.reviews.get(0).persian);
        assertEquals("متن کامل ذخیره‌شده", refreshed.reviews.get(0).persianFull);
        assertEquals("Saved reader", refreshed.reviews.get(0).readerText);
        assertEquals("خوانش ذخیره‌شده", refreshed.reviews.get(0).readerPersian);
    }
}
