package ir.rava.samples.movieprofile;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private TmdbClient tmdb;
    private final ImageLoader images = new ImageLoader();
    private RavaMovieEnricher rava;
    private Typeface typeface;
    private boolean dark;
    private FrameLayout root;
    private EditText searchInput;
    private LinearLayout results;
    private TextView searchStatus;
    private ProgressBar searchProgress;
    private MovieData currentMovie;
    private SharedPreferences preferences;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        typeface = getResources().getFont(R.font.vazirmatn_regular);
        tmdb = new TmdbClient(this);
        rava = new RavaMovieEnricher(this);
        preferences = getSharedPreferences("rava_movie_preferences", MODE_PRIVATE);
        getWindow().setStatusBarColor(background());
        getWindow().setNavigationBarColor(background());
        if (!dark) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(background());
        setContentView(root);
        showHome();
    }

    private void showHome() {
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(18), dp(14), dp(18), dp(30));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("RavaMovie", 26, true);
        top.addView(brand, new LinearLayout.LayoutParams(0, dp(50), 1));
        TextView engine = action("RAVA · GEMINI", view -> Toast.makeText(this,
                "Gemini 3.8 Flash is provided locally by Rava.", Toast.LENGTH_SHORT).show());
        top.addView(engine, new LinearLayout.LayoutParams(dp(128), dp(40)));
        page.addView(top);

        LinearLayout hero = column();
        hero.setPadding(dp(20), dp(22), dp(20), dp(22));
        GradientDrawable heroBackground = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                dark ? new int[]{0xff3b285d, 0xff17131f}
                        : new int[]{0xff6c4baa, 0xff3d275f});
        heroBackground.setCornerRadius(dp(26));
        hero.setBackground(heroBackground);
        TextView kicker = label("CINEMA, CURATED BY AI", 11, true);
        kicker.setTextColor(0xffd9c8ff);
        kicker.setLetterSpacing(.1f);
        hero.addView(kicker);
        TextView heroTitle = label("Find a film worth\nremembering", 29, true);
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setGravity(Gravity.START);
        hero.addView(heroTitle, gap(12));
        TextView heroCopy = label("Cast, story and Persian critical highlights in one beautiful profile.", 14, false);
        heroCopy.setTextColor(0xffeee7fa);
        heroCopy.setGravity(Gravity.START);
        hero.addView(heroCopy, gap(5));
        page.addView(hero, gap(8));

        LinearLayout searchCard = new LinearLayout(this);
        searchCard.setGravity(Gravity.CENTER_VERTICAL);
        searchCard.setPadding(dp(7), dp(6), dp(7), dp(6));
        searchCard.setBackground(stroked(card(), border(), 22));
        searchInput = new EditText(this);
        searchInput.setHint("Try The Godfather");
        searchInput.setTextColor(primary());
        searchInput.setHintTextColor(secondary());
        searchInput.setTextSize(15);
        searchInput.setTypeface(typeface);
        searchInput.setSingleLine(true);
        searchInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setPadding(dp(10), 0, dp(8), 0);
        searchInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
        searchCard.addView(searchInput, new LinearLayout.LayoutParams(0, dp(50), 1));
        TextView search = filledAction("SEARCH", view -> search());
        searchCard.addView(search, new LinearLayout.LayoutParams(dp(88), dp(46)));
        page.addView(searchCard, gap(16));

        LinearLayout state = new LinearLayout(this);
        state.setGravity(Gravity.CENTER_VERTICAL);
        searchProgress = new ProgressBar(this);
        searchProgress.setVisibility(View.GONE);
        state.addView(searchProgress, new LinearLayout.LayoutParams(dp(24), dp(24)));
        searchStatus = label("Powered by the Sibi TV TMDB gateway", 13, false);
        searchStatus.setTextColor(secondary());
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(0, -2, 1);
        statusParams.leftMargin = dp(9);
        state.addView(searchStatus, statusParams);
        page.addView(state, gap(14));

        results = column();
        page.addView(results, gap(8));

        addSection(page, "YOUR LIBRARY");
        TextView libraryState = label("Loading saved films…", 13, false);
        libraryState.setTextColor(secondary());
        page.addView(libraryState, gap(4));
        HorizontalScrollView libraryScroll = new HorizontalScrollView(this);
        libraryScroll.setHorizontalScrollBarEnabled(false);
        libraryScroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout library = new LinearLayout(this);
        library.setOrientation(LinearLayout.HORIZONTAL);
        library.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        library.setPadding(0, dp(2), 0, dp(5));
        libraryScroll.addView(library, new HorizontalScrollView.LayoutParams(-2, -2));
        page.addView(libraryScroll, gap(9));

        TextView attribution = label(
                "This product uses the TMDB API but is not endorsed or certified by TMDB.",
                10, false);
        attribution.setTextColor(secondary());
        attribution.setGravity(Gravity.CENTER);
        page.addView(attribution, gap(24));

        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        tmdb.savedMovies(new TmdbClient.Result<List<MovieData>>() {
            @Override public void onSuccess(List<MovieData> movies) {
                runOnUiThread(() -> {
                    if (!library.isAttachedToWindow()) return;
                    renderLibrary(library, libraryState, movies);
                });
            }

            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    if (libraryState.isAttachedToWindow()) libraryState.setText(error);
                });
            }
        });
    }

    private void renderLibrary(LinearLayout library, TextView state, List<MovieData> movies) {
        library.removeAllViews();
        if (movies.isEmpty()) {
            state.setText("Films you open will appear here for quick offline access.");
            return;
        }
        state.setText(movies.size() + (movies.size() == 1 ? " saved film" : " saved films"));
        for (MovieData movie : movies) {
            LinearLayout card = column();
            card.setPadding(dp(7), dp(7), dp(7), dp(11));
            card.setBackground(stroked(card(), border(), 18));

            ImageView poster = new ImageView(this);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            poster.setBackground(rounded(soft(), 13));
            poster.setClipToOutline(true);
            card.addView(poster, new LinearLayout.LayoutParams(dp(116), dp(170)));
            images.load(movie.posterUrl, poster);

            TextView title = label(movie.title, 13, true);
            title.setGravity(Gravity.START);
            title.setMaxLines(2);
            card.addView(title, gap(9));
            TextView facts = label(movie.year() + (movie.hasTranslation() ? "  ·  فارسی ✓" : ""),
                    11, false);
            facts.setTextColor(movie.hasTranslation() ? accent() : secondary());
            card.addView(facts, gap(4));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(view -> showDetails(movie));

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(130), -2);
            params.rightMargin = dp(10);
            library.addView(card, params);
        }
    }

    private void search() {
        String query = searchInput.getText().toString().trim();
        if (query.isEmpty()) {
            searchStatus.setText("Enter a movie title to begin");
            return;
        }
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchInput.clearFocus();
        searchProgress.setVisibility(View.VISIBLE);
        searchStatus.setText("Searching TMDB…");
        results.removeAllViews();
        tmdb.search(query, new TmdbClient.Result<List<MovieData.Summary>>() {
            @Override public void onSuccess(List<MovieData.Summary> movies) {
                runOnUiThread(() -> renderResults(movies));
            }
            @Override public void onError(String error) {
                runOnUiThread(() -> showSearchError(error));
            }
        });
    }

    private void renderResults(List<MovieData.Summary> movies) {
        searchProgress.setVisibility(View.GONE);
        if (movies.isEmpty()) {
            searchStatus.setText("No matching films found");
            return;
        }
        searchStatus.setText(movies.size() + (movies.size() == 1 ? " result" : " results"));
        for (MovieData.Summary movie : movies) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(stroked(card(), border(), 18));

            ImageView poster = new ImageView(this);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            poster.setBackground(rounded(soft(), 12));
            row.addView(poster, new LinearLayout.LayoutParams(dp(74), dp(108)));
            images.load(movie.posterUrl, poster);

            LinearLayout copy = column();
            copy.setPadding(dp(13), dp(3), dp(10), dp(3));
            TextView title = label(movie.title, 17, true);
            copy.addView(title);
            if (!movie.originalTitle.equals(movie.title)) {
                TextView original = label(movie.originalTitle, 12, false);
                original.setTextColor(secondary());
                copy.addView(original, gap(3));
            }
            TextView facts = label(String.format(Locale.US, "%s  ·  ★ %.1f",
                    movie.year(), movie.rating), 12, true);
            facts.setTextColor(accent());
            copy.addView(facts, gap(8));
            TextView overview = label(movie.overview, 12, false);
            overview.setTextColor(secondary());
            overview.setMaxLines(2);
            copy.addView(overview, gap(6));
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(view -> loadDetails(movie));
            row.setClickable(true);
            row.setFocusable(true);
            results.addView(row, gap(8));
        }
    }

    private void loadDetails(MovieData.Summary summary) {
        root.removeAllViews();
        LinearLayout loading = column();
        loading.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(this);
        loading.addView(spinner, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView text = label("Building " + summary.title + "…", 15, true);
        text.setTextColor(secondary());
        text.setGravity(Gravity.CENTER);
        loading.addView(text, gap(14));
        root.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        tmdb.details(summary.id, new TmdbClient.Result<MovieData>() {
            @Override public void onSuccess(MovieData movie) {
                runOnUiThread(() -> showDetails(movie));
            }
            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show();
                    showHome();
                });
            }
        });
    }

    private void showDetails(MovieData movie) {
        showDetails(movie, prefersPersian(movie.id));
    }

    private void showDetails(MovieData movie, boolean startPersian) {
        currentMovie = movie;
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = column();
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(18), dp(12), dp(18), dp(32));

        TextView back = action("←  BACK", view -> showHome());

        ImageView backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setBackground(rounded(soft(), 24));
        page.addView(backdrop, fixedGap(-1, 205, 0));
        images.load(movie.backdropUrl != null ? movie.backdropUrl : movie.posterUrl, backdrop);

        TextView title = label(movie.title, 27, true);
        title.setGravity(Gravity.START);
        page.addView(title, gap(18));
        if (!movie.originalTitle.equals(movie.title)) {
            TextView original = label(movie.originalTitle, 14, false);
            original.setTextColor(secondary());
            original.setGravity(Gravity.START);
            page.addView(original, gap(3));
        }
        TextView facts = label(movie.facts(), 13, true);
        facts.setTextColor(accent());
        facts.setGravity(Gravity.START);
        page.addView(facts, gap(10));

        LinearLayout links = new LinearLayout(this);
        links.setGravity(Gravity.START);
        if (!movie.imdbId.isEmpty()) {
            TextView imdb = action("IMDb · " + movie.imdbId, view -> startActivity(new Intent(
                    Intent.ACTION_VIEW, Uri.parse("https://www.imdb.com/title/" + movie.imdbId))));
            links.addView(imdb, new LinearLayout.LayoutParams(dp(150), dp(42)));
        }
        TextView tmdbLink = action("TMDB", view -> startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.themoviedb.org/movie/" + movie.id))));
        LinearLayout.LayoutParams tmdbParams = new LinearLayout.LayoutParams(dp(82), dp(42));
        tmdbParams.leftMargin = dp(8);
        links.addView(tmdbLink, tmdbParams);
        page.addView(links, gap(13));

        LinearLayout language = new LinearLayout(this);
        language.setPadding(dp(4), dp(4), dp(4), dp(4));
        language.setBackground(stroked(card(), border(), 16));
        TextView english = action("ENGLISH", null);
        TextView persian = action("فارسی", null);
        language.addView(english, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams persianParams = new LinearLayout.LayoutParams(0, dp(42), 1);
        persianParams.leftMargin = dp(5);
        language.addView(persian, persianParams);
        page.addView(language, gap(14));
        setLanguageSelection(english, persian, false);

        TextView translationState = label(movie.hasTranslation()
                ? "Persian translation is saved on this device."
                : "Choose Persian to translate and save this profile.", 12, false);
        translationState.setTextColor(accent());
        translationState.setGravity(Gravity.START);
        LinearLayout translationStatus = new LinearLayout(this);
        translationStatus.setGravity(Gravity.CENTER_VERTICAL);
        ProgressBar translationProgress = new ProgressBar(this);
        translationProgress.setVisibility(View.GONE);
        translationStatus.addView(translationProgress,
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout.LayoutParams translationTextParams = new LinearLayout.LayoutParams(0, -2, 1);
        translationTextParams.leftMargin = dp(8);
        translationStatus.addView(translationState, translationTextParams);
        page.addView(translationStatus, gap(9));

        addSection(page, "STORY");
        TextView overview = bodyCard(movie.overview.isEmpty()
                ? "No synopsis is available for this title." : movie.overview);
        overview.setGravity(Gravity.START);
        page.addView(overview);

        if (!movie.genres.isEmpty()) {
            addSection(page, "GENRES");
            page.addView(bodyCard(movie.genres));
        }
        if (!movie.castMembers.isEmpty()) {
            addSection(page, "LEAD CAST");
            page.addView(castStrip(movie.castMembers));
        }

        addSection(page, "PROFESSIONAL CRITICISM");
        TextView reviewState = label(movie.criticsLoaded
                ? movie.reviews.isEmpty() ? "No professional criticism was found."
                        : movie.reviews.size() + " sourced critical viewpoints"
                : "Gemini is finding published professional reviews…", 13, true);
        reviewState.setTextColor(accent());
        reviewState.setGravity(Gravity.START);
        page.addView(reviewState, gap(4));
        LinearLayout reviewList = column();
        page.addView(reviewList, gap(8));
        renderReviews(reviewList, movie.reviews, false);

        boolean[] showingPersian = {false};
        boolean[] translating = {false};
        boolean[] pendingPersian = {false};
        Runnable[] translate = new Runnable[1];
        Runnable showEnglish = () -> {
            showingPersian[0] = false;
            pendingPersian[0] = false;
            setLanguageSelection(english, persian, false);
            overview.setText(movie.overview.isEmpty()
                    ? "No synopsis is available for this title." : movie.overview);
            setBodyDirection(overview, false);
            renderReviews(reviewList, movie.reviews, false);
            if (translating[0]) {
                translationProgress.setVisibility(View.VISIBLE);
                translationState.setText("Gemini 3.8 Flash is translating Persian…");
            } else {
                translationProgress.setVisibility(View.GONE);
                translationState.setText(movie.hasTranslation()
                        ? "Persian translation is saved on this device."
                        : "Choose Persian to translate and save this profile.");
            }
        };
        Runnable showPersian = () -> {
            showingPersian[0] = true;
            setLanguageSelection(english, persian, true);
            overview.setText(movie.persianOverview);
            setBodyDirection(overview, true);
            renderReviews(reviewList, movie.reviews, true);
            translationProgress.setVisibility(View.GONE);
            translationState.setText("Translated by Gemini 3.8 Flash · saved on this device");
        };
        translate[0] = () -> {
            if (movie.hasTranslation()) {
                showPersian.run();
                return;
            }
            if (!movie.criticsLoaded) {
                pendingPersian[0] = true;
                translationProgress.setVisibility(View.VISIBLE);
                translationState.setText("Gemini will translate after finding professional reviews…");
                return;
            }
            if (translating[0]) return;
            translating[0] = true;
            translationProgress.setVisibility(View.VISIBLE);
            translationState.setText("Gemini 3.8 Flash is translating Persian…");
            rava.enrich(movie, new RavaMovieEnricher.Result() {
                @Override public void onSuccess() {
                    runOnUiThread(() -> {
                        translating[0] = false;
                        translationProgress.setVisibility(View.GONE);
                        tmdb.saveTranslation(movie);
                        if (showingPersian[0]) showPersian.run();
                        else translationState.setText(
                                "Persian translation is saved on this device.");
                    });
                }

                @Override public void onError(String error) {
                    runOnUiThread(() -> {
                        translating[0] = false;
                        translationProgress.setVisibility(View.GONE);
                        showingPersian[0] = false;
                        setLanguageSelection(english, persian, false);
                        translationState.setText("Translation unavailable: " + error);
                    });
                }
            });
        };
        english.setOnClickListener(view -> {
            rememberLanguage(movie.id, false);
            showEnglish.run();
        });
        persian.setOnClickListener(view -> {
            rememberLanguage(movie.id, true);
            showingPersian[0] = true;
            setLanguageSelection(english, persian, true);
            translate[0].run();
        });

        if (!movie.criticsLoaded) {
            tmdb.criticismSource(movie, new TmdbClient.Result<MovieData.CriticismSource>() {
                @Override public void onSuccess(MovieData.CriticismSource source) {
                    rava.findCriticReviews(movie, source, new RavaMovieEnricher.Result() {
                        @Override public void onSuccess() {
                            runOnUiThread(() -> {
                                tmdb.saveCritics(movie);
                                reviewState.setText(movie.reviews.isEmpty()
                                        ? "No professional criticism was found."
                                        : movie.reviews.size() + " sourced critical viewpoints");
                                if (!showingPersian[0]) renderReviews(
                                        reviewList, movie.reviews, false);
                                if (pendingPersian[0]) translate[0].run();
                            });
                        }

                        @Override public void onError(String error) {
                            runOnUiThread(() -> {
                                reviewState.setText("Professional reviews unavailable: " + error);
                                pendingPersian[0] = false;
                                translationProgress.setVisibility(View.GONE);
                            });
                        }
                    });
                }

                @Override public void onError(String error) {
                    runOnUiThread(() -> {
                        reviewState.setText("Professional reviews unavailable: " + error);
                        pendingPersian[0] = false;
                        translationProgress.setVisibility(View.GONE);
                    });
                }
            });
        }

        if (startPersian) persian.performClick();

        TextView source = label("Metadata and reviews: TMDB · External identity: IMDb", 10, false);
        source.setTextColor(secondary());
        source.setGravity(Gravity.CENTER);
        page.addView(source, gap(28));
        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams floatingBack = new FrameLayout.LayoutParams(dp(96), dp(40));
        floatingBack.leftMargin = dp(30);
        floatingBack.topMargin = dp(24);
        root.addView(back, floatingBack);
        scroll.setFocusableInTouchMode(true);
        scroll.requestFocus();
        scroll.post(() -> scroll.scrollTo(0, 0));
        scroll.postDelayed(() -> scroll.scrollTo(0, 0), 500);
        scroll.postDelayed(() -> scroll.scrollTo(0, 0), 1_500);
    }

    private void renderReviews(LinearLayout parent, List<MovieData.Review> reviews,
            boolean translated) {
        parent.removeAllViews();
        if (reviews.isEmpty()) {
            TextView empty = bodyCard("Professional review summaries will appear here.");
            empty.setTextColor(secondary());
            empty.setGravity(Gravity.START);
            parent.addView(empty);
            return;
        }
        for (MovieData.Review review : reviews) {
            LinearLayout card = column();
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(stroked(card(), border(), 18));
            TextView author = label(review.critic + " · " + review.outlet, 12, true);
            author.setTextColor(accent());
            card.addView(author);
            String content = translated && review.persian != null && !review.persian.isEmpty()
                    ? review.persian : review.original;
            TextView text = label(content, 14, false);
            setBodyDirection(text, translated);
            text.setLineSpacing(0, 1.2f);
            text.setMaxLines(4);
            card.addView(text, gap(9));
            TextView readMore = filledAction("READ FULL REVIEW  →", view -> {
                if (review.sourceUrl.isEmpty()) showReview(review, translated);
                else showArticleReader(review, translated);
            });
            card.addView(readMore, fixedGap(-1, 46, 12));
            parent.addView(card, gap(8));
        }
    }

    private void showReview(MovieData.Review review, boolean startPersian) {
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(18), dp(74), dp(18), dp(36));

        TextView critic = label(review.critic, 27, true);
        critic.setGravity(Gravity.START);
        page.addView(critic);
        TextView outlet = label(review.outlet, 14, true);
        outlet.setTextColor(accent());
        outlet.setGravity(Gravity.START);
        page.addView(outlet, gap(6));

        LinearLayout language = new LinearLayout(this);
        language.setPadding(dp(4), dp(4), dp(4), dp(4));
        language.setBackground(stroked(card(), border(), 16));
        TextView english = action("ENGLISH", null);
        TextView persian = action("فارسی", null);
        language.addView(english, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams persianParams = new LinearLayout.LayoutParams(0, dp(42), 1);
        persianParams.leftMargin = dp(5);
        language.addView(persian, persianParams);
        page.addView(language, gap(18));

        TextView body = bodyCard(review.fullText);
        body.setLineSpacing(0, 1.22f);
        page.addView(body, gap(18));
        boolean[] showingPersian = {false};
        Runnable showEnglish = () -> {
            showingPersian[0] = false;
            setLanguageSelection(english, persian, false);
            body.setText(review.fullText);
            setBodyDirection(body, false);
        };
        Runnable showPersian = () -> {
            if (review.persianFull == null || review.persianFull.isEmpty()) {
                Toast.makeText(this, "Translate the profile to Persian first.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            showingPersian[0] = true;
            setLanguageSelection(english, persian, true);
            body.setText(review.persianFull);
            setBodyDirection(body, true);
        };
        english.setOnClickListener(view -> showEnglish.run());
        persian.setOnClickListener(view -> showPersian.run());
        if (startPersian && review.persianFull != null && !review.persianFull.isEmpty()) {
            showPersian.run();
        } else {
            showEnglish.run();
        }

        if (!review.sourceUrl.isEmpty()) {
            TextView source = filledAction("READ ORIGINAL SOURCE WITH AI  →",
                    view -> showArticleReader(review, showingPersian[0]));
            page.addView(source, fixedGap(-1, 50, 18));
        }

        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        TextView back = action("←  PROFILE", view -> {
            if (currentMovie == null) showHome();
            else showDetails(currentMovie, showingPersian[0]);
        });
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(dp(106), dp(40));
        backParams.leftMargin = dp(30);
        backParams.topMargin = dp(24);
        root.addView(back, backParams);
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void showArticleReader(MovieData.Review review, boolean startPersian) {
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setPadding(dp(18), dp(74), dp(18), dp(36));

        TextView eyebrow = label("AI READER · " + review.outlet.toUpperCase(Locale.US), 11, true);
        eyebrow.setTextColor(accent());
        eyebrow.setLetterSpacing(.08f);
        page.addView(eyebrow);
        TextView title = label(review.readerTitle == null || review.readerTitle.isEmpty()
                ? review.critic + " on " + (currentMovie == null
                        ? "this film" : currentMovie.title) : review.readerTitle, 25, true);
        title.setGravity(Gravity.START);
        page.addView(title, gap(10));
        TextView byline = label(review.readerByline == null || review.readerByline.isEmpty()
                ? review.critic : review.readerByline, 13, false);
        byline.setTextColor(secondary());
        page.addView(byline, gap(5));

        LinearLayout language = new LinearLayout(this);
        language.setPadding(dp(4), dp(4), dp(4), dp(4));
        language.setBackground(stroked(card(), border(), 16));
        TextView english = action("ENGLISH", null);
        TextView persian = action("فارسی", null);
        language.addView(english, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams persianParams = new LinearLayout.LayoutParams(0, dp(42), 1);
        persianParams.leftMargin = dp(5);
        language.addView(persian, persianParams);
        page.addView(language, gap(18));

        LinearLayout stateRow = new LinearLayout(this);
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        ProgressBar progress = new ProgressBar(this);
        stateRow.addView(progress, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView state = label("Loading the published source…", 12, true);
        state.setTextColor(accent());
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(0, -2, 1);
        stateParams.leftMargin = dp(9);
        stateRow.addView(state, stateParams);
        page.addView(stateRow, gap(14));

        TextView body = bodyCard(review.readerText == null || review.readerText.isEmpty()
                ? "The AI reading edition will appear here." : review.readerText);
        body.setLineSpacing(0, 1.22f);
        page.addView(body, gap(14));
        TextView sourceNote = label("Source: " + Uri.parse(review.sourceUrl).getHost(), 10, false);
        sourceNote.setTextColor(secondary());
        page.addView(sourceNote, gap(14));

        boolean[] showingPersian = {false};
        boolean[] translating = {false};
        boolean[] loading = {review.readerText == null || review.readerText.isEmpty()};
        boolean[] pendingPersian = {startPersian};
        Runnable showEnglish = () -> {
            showingPersian[0] = false;
            setLanguageSelection(english, persian, false);
            body.setText(review.readerText);
            setBodyDirection(body, false);
            progress.setVisibility(View.GONE);
            state.setText("AI reading edition · saved on this device");
        };
        Runnable showPersian = () -> {
            showingPersian[0] = true;
            setLanguageSelection(english, persian, true);
            body.setText(review.readerPersian);
            setBodyDirection(body, true);
            progress.setVisibility(View.GONE);
            state.setText("Persian AI reading edition · saved on this device");
        };
        Runnable[] translate = new Runnable[1];
        translate[0] = () -> {
            if (review.readerPersian != null && !review.readerPersian.isEmpty()) {
                showPersian.run();
                return;
            }
            if (loading[0]) {
                pendingPersian[0] = true;
                setLanguageSelection(english, persian, true);
                progress.setVisibility(View.VISIBLE);
                state.setText("Persian translation will start after AI Reader is ready…");
                return;
            }
            if (translating[0]) return;
            translating[0] = true;
            showingPersian[0] = true;
            setLanguageSelection(english, persian, true);
            progress.setVisibility(View.VISIBLE);
            state.setText("Gemini 3.8 Flash is translating this article…");
            rava.translateArticle(review, new RavaMovieEnricher.Result() {
                @Override public void onSuccess() {
                    runOnUiThread(() -> {
                        translating[0] = false;
                        if (currentMovie != null) tmdb.saveTranslation(currentMovie);
                        showPersian.run();
                    });
                }

                @Override public void onError(String error) {
                    runOnUiThread(() -> {
                        translating[0] = false;
                        showingPersian[0] = false;
                        setLanguageSelection(english, persian, false);
                        progress.setVisibility(View.GONE);
                        state.setText("Persian translation unavailable: " + error);
                    });
                }
            });
        };
        english.setOnClickListener(view -> {
            if (currentMovie != null) rememberLanguage(currentMovie.id, false);
            pendingPersian[0] = false;
            if (!loading[0]) showEnglish.run();
        });
        persian.setOnClickListener(view -> {
            if (currentMovie != null) rememberLanguage(currentMovie.id, true);
            translate[0].run();
        });

        if (!loading[0]) {
            if (startPersian) translate[0].run();
            else showEnglish.run();
        } else {
            setLanguageSelection(english, persian, startPersian);
            tmdb.articleSource(review, new TmdbClient.Result<MovieData.ArticleSource>() {
                @Override public void onSuccess(MovieData.ArticleSource source) {
                    runOnUiThread(() -> state.setText("Gemini is preparing an AI reading edition…"));
                    rava.loadArticle(review, source, new RavaMovieEnricher.Result() {
                        @Override public void onSuccess() {
                            runOnUiThread(() -> {
                                loading[0] = false;
                                title.setText(review.readerTitle);
                                byline.setText(review.readerByline);
                                if (currentMovie != null) tmdb.saveReader(currentMovie);
                                if (pendingPersian[0]) translate[0].run();
                                else showEnglish.run();
                            });
                        }

                        @Override public void onError(String error) {
                            runOnUiThread(() -> {
                                loading[0] = false;
                                progress.setVisibility(View.GONE);
                                state.setText("AI Reader unavailable: " + error);
                            });
                        }
                    });
                }

                @Override public void onError(String error) {
                    runOnUiThread(() -> {
                        loading[0] = false;
                        progress.setVisibility(View.GONE);
                        state.setText("Could not load source: " + error);
                    });
                }
            });
        }

        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        TextView back = action("←  REVIEWS", view -> {
            if (currentMovie != null) showDetails(currentMovie, showingPersian[0]);
            else showHome();
        });
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(dp(106), dp(40));
        backParams.leftMargin = dp(30);
        backParams.topMargin = dp(24);
        root.addView(back, backParams);
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void setLanguageSelection(TextView english, TextView persian, boolean isPersian) {
        english.setBackground(isPersian ? rounded(Color.TRANSPARENT, 13)
                : rounded(0xff65469e, 13));
        english.setTextColor(isPersian ? secondary() : Color.WHITE);
        persian.setBackground(isPersian ? rounded(0xff65469e, 13)
                : rounded(Color.TRANSPARENT, 13));
        persian.setTextColor(isPersian ? Color.WHITE : secondary());
    }

    private boolean prefersPersian(int movieId) {
        return preferences.getBoolean("persian_" + movieId, false);
    }

    private void rememberLanguage(int movieId, boolean persian) {
        preferences.edit().putBoolean("persian_" + movieId, persian).apply();
    }

    private void setBodyDirection(TextView view, boolean rtl) {
        view.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        view.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        view.setGravity(Gravity.TOP | (rtl ? Gravity.RIGHT : Gravity.LEFT));
    }

    private View castStrip(List<MovieData.CastMember> cast) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setPadding(0, dp(2), 0, dp(4));
        for (MovieData.CastMember member : cast) {
            LinearLayout card = column();
            card.setPadding(dp(7), dp(7), dp(7), dp(10));
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(stroked(card(), border(), 18));

            ImageView photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setBackground(rounded(soft(), 14));
            photo.setClipToOutline(true);
            card.addView(photo, new LinearLayout.LayoutParams(dp(96), dp(126)));
            images.load(member.photoUrl, photo);

            TextView name = label(member.name, 12, true);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            card.addView(name, gap(9));
            if (!member.character.isEmpty()) {
                TextView role = label(member.character, 10, false);
                role.setTextColor(secondary());
                role.setGravity(Gravity.CENTER);
                role.setMaxLines(2);
                card.addView(role, gap(3));
            }
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(dp(112), -2);
            cardParams.rightMargin = dp(10);
            row.addView(card, cardParams);
        }
        scroll.addView(row, new HorizontalScrollView.LayoutParams(-2, -2));
        scroll.post(() -> scroll.scrollTo(0, 0));
        return scroll;
    }

    private void showSearchError(String error) {
        searchProgress.setVisibility(View.GONE);
        searchStatus.setText(error);
    }

    private void addSection(LinearLayout page, String value) {
        TextView section = label(value, 17, true);
        section.setGravity(Gravity.START);
        page.addView(section, gap(22));
    }

    private TextView bodyCard(String value) {
        TextView view = label(value, 14, false);
        view.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        view.setLineSpacing(0, 1.18f);
        view.setPadding(dp(16), dp(14), dp(16), dp(14));
        view.setBackground(stroked(card(), border(), 18));
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView label(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(primary());
        view.setTypeface(typeface, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private TextView action(String value, View.OnClickListener listener) {
        TextView view = label(value, 12, true);
        view.setTextColor(accent());
        view.setGravity(Gravity.CENTER);
        view.setBackground(stroked(softAccent(), accentBorder(), 13));
        view.setOnClickListener(listener);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private TextView filledAction(String value, View.OnClickListener listener) {
        TextView view = label(value, 13, true);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        view.setBackground(rounded(0xff65469e, 17));
        view.setOnClickListener(listener);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        return params;
    }

    private LinearLayout.LayoutParams fixedGap(int width, int height, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, dp(height));
        params.topMargin = dp(top);
        return params;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable value = new GradientDrawable();
        value.setColor(color);
        value.setCornerRadius(dp(radius));
        return value;
    }

    private GradientDrawable stroked(int color, int stroke, int radius) {
        GradientDrawable value = rounded(color, radius);
        value.setStroke(dp(1), stroke);
        return value;
    }

    private int background() { return dark ? 0xff121116 : 0xfff7f5fa; }
    private int card() { return dark ? 0xff211f26 : Color.WHITE; }
    private int soft() { return dark ? 0xff302d36 : 0xffece8f1; }
    private int softAccent() { return dark ? 0xff302840 : 0xfff4effc; }
    private int primary() { return dark ? 0xfff4f0f7 : 0xff201d24; }
    private int secondary() { return dark ? 0xffbdb5c4 : 0xff716a77; }
    private int border() { return dark ? 0xff46414c : 0xffe4dfe8; }
    private int accent() { return dark ? 0xffd8bdff : 0xff624394; }
    private int accentBorder() { return dark ? 0xff6f578e : 0xffd9c9ed; }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        rava.close();
        tmdb.close();
        images.close();
        super.onDestroy();
    }
}
