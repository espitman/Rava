package ir.rava.samples.movieprofile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String PREFS = "movie_profile_settings";
    private static final String TOKEN = "tmdb_read_token";

    private final TmdbClient tmdb = new TmdbClient();
    private final ImageLoader images = new ImageLoader();
    private RavaMovieEnricher rava;
    private Typeface typeface;
    private boolean dark;
    private FrameLayout root;
    private EditText searchInput;
    private LinearLayout results;
    private TextView searchStatus;
    private ProgressBar searchProgress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        typeface = getResources().getFont(R.font.vazirmatn_regular);
        rava = new RavaMovieEnricher(this);
        getWindow().setStatusBarColor(background());
        getWindow().setNavigationBarColor(background());
        if (!dark) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root = new FrameLayout(this);
        root.setBackgroundColor(background());
        setContentView(root);
        showHome();
    }

    private void showHome() {
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(18), dp(14), dp(18), dp(30));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("RavaMovie", 26, true);
        top.addView(brand, new LinearLayout.LayoutParams(0, dp(50), 1));
        TextView settings = action("TMDB Token", view -> showTokenDialog());
        top.addView(settings, new LinearLayout.LayoutParams(dp(110), dp(40)));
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
        TextView heroTitle = label("فیلمت را پیدا کن", 29, true);
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setGravity(Gravity.END);
        hero.addView(heroTitle, gap(12));
        TextView heroCopy = label("مشخصات، عوامل و نقدهای ترجمه‌شده در یک صفحه", 14, false);
        heroCopy.setTextColor(0xffeee7fa);
        heroCopy.setGravity(Gravity.END);
        hero.addView(heroCopy, gap(5));
        page.addView(hero, gap(8));

        LinearLayout searchCard = new LinearLayout(this);
        searchCard.setGravity(Gravity.CENTER_VERTICAL);
        searchCard.setPadding(dp(7), dp(6), dp(7), dp(6));
        searchCard.setBackground(stroked(card(), border(), 22));
        searchInput = new EditText(this);
        searchInput.setHint("نام فیلم؛ مثلاً The Godfather");
        searchInput.setTextColor(primary());
        searchInput.setHintTextColor(secondary());
        searchInput.setTextSize(15);
        searchInput.setTypeface(typeface);
        searchInput.setSingleLine(true);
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
        TextView search = filledAction("جست‌وجو", view -> search());
        searchCard.addView(search, new LinearLayout.LayoutParams(dp(88), dp(46)));
        page.addView(searchCard, gap(16));

        LinearLayout state = new LinearLayout(this);
        state.setGravity(Gravity.CENTER_VERTICAL);
        searchProgress = new ProgressBar(this);
        searchProgress.setVisibility(View.GONE);
        state.addView(searchProgress, new LinearLayout.LayoutParams(dp(24), dp(24)));
        searchStatus = label(token().isEmpty()
                ? "برای شروع، TMDB Token را وارد کن" : "نام یک فیلم را جست‌وجو کن", 13, false);
        searchStatus.setTextColor(secondary());
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(0, -2, 1);
        statusParams.leftMargin = dp(9);
        state.addView(searchStatus, statusParams);
        page.addView(state, gap(14));

        results = column();
        page.addView(results, gap(8));

        TextView attribution = label(
                "This product uses the TMDB API but is not endorsed or certified by TMDB.",
                10, false);
        attribution.setTextColor(secondary());
        attribution.setGravity(Gravity.CENTER);
        page.addView(attribution, gap(24));

        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
    }

    private void search() {
        String query = searchInput.getText().toString().trim();
        String token = token();
        if (token.isEmpty()) {
            showTokenDialog();
            return;
        }
        if (query.isEmpty()) {
            searchStatus.setText("نام فیلم را بنویس");
            return;
        }
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchProgress.setVisibility(View.VISIBLE);
        searchStatus.setText("در حال جست‌وجو در TMDB…");
        results.removeAllViews();
        tmdb.search(token, query, new TmdbClient.Result<List<MovieData.Summary>>() {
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
            searchStatus.setText("فیلمی پیدا نشد");
            return;
        }
        searchStatus.setText(movies.size() + " نتیجه");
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
        TextView text = label("در حال ساخت صفحهٔ " + summary.title + "…", 15, true);
        text.setTextColor(secondary());
        text.setGravity(Gravity.CENTER);
        loading.addView(text, gap(14));
        root.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        tmdb.details(token(), summary.id, new TmdbClient.Result<MovieData>() {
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
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(18), dp(12), dp(18), dp(32));

        TextView back = action("بازگشت", view -> showHome());
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(dp(84), dp(40));
        page.addView(back, backParams);

        ImageView backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setBackground(rounded(soft(), 24));
        page.addView(backdrop, fixedGap(-1, 205, 12));
        images.load(movie.backdropUrl != null ? movie.backdropUrl : movie.posterUrl, backdrop);

        TextView title = label(movie.title, 27, true);
        title.setGravity(Gravity.END);
        page.addView(title, gap(18));
        if (!movie.originalTitle.equals(movie.title)) {
            TextView original = label(movie.originalTitle, 14, false);
            original.setTextColor(secondary());
            original.setGravity(Gravity.END);
            page.addView(original, gap(3));
        }
        TextView facts = label(movie.facts(), 13, true);
        facts.setTextColor(accent());
        facts.setGravity(Gravity.END);
        page.addView(facts, gap(10));

        LinearLayout links = new LinearLayout(this);
        links.setGravity(Gravity.END);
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

        addSection(page, "داستان");
        TextView overview = bodyCard(movie.overview.isEmpty()
                ? "خلاصه‌ای در TMDB ثبت نشده است." : movie.overview);
        overview.setGravity(Gravity.END);
        page.addView(overview);

        if (!movie.genres.isEmpty()) {
            addSection(page, "ژانرها");
            page.addView(bodyCard(movie.genres));
        }
        if (!movie.cast.isEmpty()) {
            addSection(page, "بازیگران اصلی");
            page.addView(bodyCard(movie.cast));
        }

        addSection(page, "نقدهای فارسی");
        boolean hasTranslatableContent = !movie.overview.isEmpty() || !movie.reviews.isEmpty();
        TextView translationState = label(!hasTranslatableContent
                ? "متنی برای ترجمه پیدا نشد."
                : movie.reviews.isEmpty()
                        ? "Gemini در حال ترجمهٔ خلاصه است؛ نقدی در TMDB پیدا نشد."
                        : "Gemini 3.8 Flash در Rava در حال ترجمه است…", 13, true);
        translationState.setTextColor(accent());
        translationState.setGravity(Gravity.END);
        page.addView(translationState, gap(4));
        LinearLayout reviewList = column();
        page.addView(reviewList, gap(8));
        if (hasTranslatableContent) {
            rava.enrich(movie, new RavaMovieEnricher.Result() {
                @Override public void onSuccess() {
                    runOnUiThread(() -> {
                        translationState.setText(movie.reviews.isEmpty()
                                ? "خلاصه با Gemini 3.8 Flash ترجمه شد؛ نقدی پیدا نشد."
                                : "ترجمه‌شده با Gemini 3.8 Flash · Rava");
                        overview.setText(movie.persianOverview);
                        renderReviews(reviewList, movie.reviews, true);
                    });
                }
                @Override public void onError(String error) {
                    runOnUiThread(() -> {
                        translationState.setText("ترجمه انجام نشد: " + error);
                        renderReviews(reviewList, movie.reviews, false);
                    });
                }
            });
        }

        TextView source = label("اطلاعات و نقدها: TMDB · شناسه و لینک مقصد: IMDb", 10, false);
        source.setTextColor(secondary());
        source.setGravity(Gravity.CENTER);
        page.addView(source, gap(28));
        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
    }

    private void renderReviews(LinearLayout parent, List<MovieData.Review> reviews,
            boolean translated) {
        parent.removeAllViews();
        for (MovieData.Review review : reviews) {
            LinearLayout card = column();
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(stroked(card(), border(), 18));
            TextView author = label(review.author + " · TMDB", 12, true);
            author.setTextColor(accent());
            card.addView(author);
            String content = translated && review.persian != null && !review.persian.isEmpty()
                    ? review.persian : review.original;
            TextView text = label(content, 14, false);
            text.setGravity(Gravity.END);
            text.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
            text.setLineSpacing(0, 1.2f);
            card.addView(text, gap(9));
            parent.addView(card, gap(8));
        }
    }

    private void showTokenDialog() {
        EditText input = new EditText(this);
        input.setHint("TMDB API Read Access Token");
        input.setText(token());
        input.setSingleLine(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setPadding(dp(20), dp(10), dp(20), dp(10));
        new AlertDialog.Builder(this)
                .setTitle("TMDB access")
                .setMessage("توکن Read Access را از تنظیمات حساب TMDB بگیر. توکن فقط در حافظهٔ خصوصی این اپ ذخیره می‌شود.")
                .setView(input)
                .setNegativeButton("انصراف", null)
                .setPositiveButton("ذخیره", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(TOKEN, value).apply();
                    searchStatus.setText(value.isEmpty()
                            ? "برای شروع، TMDB Token را وارد کن" : "توکن ذخیره شد؛ فیلم را جست‌وجو کن");
                })
                .show();
    }

    private String token() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getString(TOKEN, "").trim();
    }

    private void showSearchError(String error) {
        searchProgress.setVisibility(View.GONE);
        searchStatus.setText(error);
    }

    private void addSection(LinearLayout page, String value) {
        TextView section = label(value, 17, true);
        section.setGravity(Gravity.END);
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
