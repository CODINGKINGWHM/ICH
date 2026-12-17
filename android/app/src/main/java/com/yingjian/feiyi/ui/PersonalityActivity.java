package com.yingjian.feiyi.ui;

import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.TextViewCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.snackbar.Snackbar;
import android.widget.RadioGroup;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.data.Models.Heritage;
import com.yingjian.feiyi.data.Models.InterestRequest;
import com.yingjian.feiyi.data.Repository;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class PersonalityActivity extends AppCompatActivity {
    private static final int[] LABELS = {R.string.my_interest_craft, R.string.my_interest_art,
            R.string.my_interest_opera, R.string.my_interest_music, R.string.my_interest_customs,
            R.string.my_interest_games};

    private ScrollView scroll;
    private LinearLayout content;
    private int[] choices;
    private int[] saved;
    private int step;
    private String scope;
    private final int[] favoriteScores = new int[LABELS.length];
    private ArrayList<String> favoriteTitles;
    private final List<Long> favoriteIds = new ArrayList<>();
    private String requesting;

    static Intent intent(Context context, String scope, List<Heritage> favorites) {
        int[] favoriteScores = new int[LABELS.length];
        long[] ids = new long[Math.min(20, favorites.size())];
        var titles = new ArrayList<String>();
        for (int i = 0; i < favorites.size(); i++) {
            Heritage favorite = favorites.get(i);
            InterestQuiz.Axis axis = InterestQuiz.Axis.category(favorite.category, favorite.artKey);
            if (axis != null) favoriteScores[axis.ordinal()]++;
            if (favorite.title != null && !favorite.title.trim().isEmpty()) titles.add(favorite.title);
            if (i < ids.length) ids[i] = favorite.id;
        }
        return new Intent(context, PersonalityActivity.class).putExtra("scope", scope)
                .putExtra("favoriteScores", favoriteScores).putExtra("favoriteIds", ids)
                .putStringArrayListExtra("favoriteTitles", titles);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        scope = getIntent().getStringExtra("scope");
        if (scope == null || scope.isEmpty()) scope = "guest";
        saved = readResult();
        if (state != null) {
            choices = state.getIntArray("choices");
            step = state.getInt("step");
        }
        int[] counts = getIntent().getIntArrayExtra("favoriteScores");
        if (counts != null && counts.length == favoriteScores.length) {
            System.arraycopy(counts, 0, favoriteScores, 0, counts.length);
        }
        favoriteTitles = getIntent().getStringArrayListExtra("favoriteTitles");
        if (favoriteTitles == null) favoriteTitles = new ArrayList<>();
        long[] ids = getIntent().getLongArrayExtra("favoriteIds");
        if (ids != null) for (long id : ids) favoriteIds.add(id);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle(R.string.my_personality);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setMinimumHeight(dp(56));
        toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(12), dp(22), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (choices == null) finish();
                else if (step > 0) { step--; render(); }
                else { choices = null; render(); }
            }
        });
        render();
    }

    private void render() {
        content.removeAllViews();
        if (choices != null) showQuestion();
        else if (saved != null) showResult();
        else {
            addText(getString(R.string.my_personality), R.style.Feiyi_Headline);
            addText(getString(R.string.my_quiz_intro), R.style.Feiyi_Copy);
            addButton(R.string.my_quiz_start, this::begin);
            showFavorites();
        }
        scroll.scrollTo(0, 0);
    }

    private void begin() {
        choices = new int[InterestQuiz.QUESTIONS.length];
        Arrays.fill(choices, -1);
        step = 0;
        render();
    }

    private void showQuestion() {
        var question = InterestQuiz.QUESTIONS[step];
        addText(getString(R.string.my_quiz_step, step + 1, choices.length), R.style.Feiyi_Copy);
        addText(question.text(), R.style.Feiyi_Headline);
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        content.addView(group, new LinearLayout.LayoutParams(-1, -2));
        var options = question.options();
        int[] ids = new int[options.length];
        for (int index = 0; index < options.length; index++) {
            MaterialRadioButton choice = new MaterialRadioButton(this);
            ids[index] = View.generateViewId();
            choice.setId(ids[index]);
            choice.setText(options[index].text());
            choice.setMinHeight(dp(64));
            choice.setPadding(dp(4), dp(8), dp(6), dp(8));
            group.addView(choice, new RadioGroup.LayoutParams(-1, -2));
        }
        if (choices[step] >= 0) group.check(ids[choices[step]]);
        boolean last = step == choices.length - 1;
        MaterialButton advance = addButton(last ? R.string.my_quiz_result : R.string.my_quiz_next, () -> {
            if (last) {
                saved = choices;
                StringBuilder answer = new StringBuilder();
                for (int choice : saved) answer.append(choice);
                getSharedPreferences("heritage_interests", MODE_PRIVATE).edit().putString(scope, answer.toString()).apply();
                choices = null;
            } else step++;
            render();
        });
        advance.setEnabled(choices[step] >= 0);
        group.setOnCheckedChangeListener((buttons, checked) -> {
            for (int i = 0; i < ids.length; i++) {
                if (ids[i] == checked) {
                    choices[step] = i;
                    advance.setEnabled(true);
                    break;
                }
            }
        });
        if (step > 0) addButton(R.string.my_quiz_prev, () -> { step--; render(); });
    }

    private void showResult() {
        InterestQuiz.Result result = InterestQuiz.score(saved);
        addText(getString(R.string.my_quiz_primary, getText(LABELS[result.primary().ordinal()])), R.style.Feiyi_Headline);
        if (result.secondary() != null) {
            addText(getString(R.string.my_quiz_secondary, getText(LABELS[result.secondary().ordinal()])), R.style.Feiyi_Copy);
        }
        addText(getString(R.string.my_quiz_interest_profile), com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        addRadar(result.scores(), 3);
        showRecommendations(result);
        showFavorites();
        addButton(R.string.my_quiz_redo, this::begin);
    }

    private void showRecommendations(InterestQuiz.Result result) {
        var venues = InterestVenues.select(result.scores(), favoriteScores, favoriteTitles);
        CharSequence primary = getText(LABELS[result.primary().ordinal()]);
        var followed = new java.util.StringJoiner("、");
        for (String title : favoriteTitles.subList(0, Math.min(3, favoriteTitles.size()))) {
            followed.add("「" + title + "」");
        }
        TextView heading = addText(getString(R.string.my_recommendations),
                com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        TextView intro = addText(followed.length() == 0 ? getString(R.string.my_recommendation_intro, primary)
                : getString(R.string.my_recommendation_favorites, primary, followed), R.style.Feiyi_Copy);
        if (venues.isEmpty()) return;
        addVenue(content, venues.get(0), true);
        if (venues.size() > 1) {
            var additional = new LinearLayout(this);
            additional.setOrientation(LinearLayout.VERTICAL);
            additional.setVisibility(View.GONE);
            for (InterestVenues.Venue venue : venues.subList(1, venues.size())) addVenue(additional, venue, false);
            var toggle = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            toggle.setText(R.string.my_more_venues);
            toggle.setOnClickListener(view -> {
                boolean show = additional.getVisibility() != View.VISIBLE;
                additional.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(show ? R.string.my_fewer_venues : R.string.my_more_venues);
            });
            var margin = new LinearLayout.LayoutParams(-2, -2);
            margin.bottomMargin = dp(14);
            content.addView(toggle, margin);
            content.addView(additional, new LinearLayout.LayoutParams(-1, -2));
        }
        if (!scope.equals("guest")) personalizeRecommendations(result, venues, heading, intro);
    }

    private void addVenue(LinearLayout parent, InterestVenues.Venue venue, boolean primary) {
        var card = new MaterialCardView(this);
        card.setCardBackgroundColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceVariant));
        card.setRadius(dp(16));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(MaterialColors.getColor(card, primary
                ? com.google.android.material.R.attr.colorPrimary : com.google.android.material.R.attr.colorOutline));
        var body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(6));
        card.addView(body, new LinearLayout.LayoutParams(-1, -2));
        addText(body, venue.name(), primary
                ? com.google.android.material.R.style.TextAppearance_Material3_TitleLarge
                : com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        addText(body, venue.region(), R.style.Feiyi_Copy);
        String matched = favoriteTitles.stream().filter(venue::matches).findFirst().orElse(null);
        addText(body, matched == null ? venue.focus()
                : getString(R.string.my_recommendation_match, matched, venue.focus()), R.style.Feiyi_Copy);
        var source = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        source.setText(R.string.my_recommendation_source);
        source.setOnClickListener(view -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(venue.url())));
            } catch (ActivityNotFoundException unavailable) {
                Snackbar.make(content, R.string.my_recommendation_link_unavailable, Snackbar.LENGTH_SHORT).show();
            }
        });
        body.addView(source, new LinearLayout.LayoutParams(-2, -2));
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(card, params);
    }

    private void personalizeRecommendations(InterestQuiz.Result result, List<InterestVenues.Venue> venues,
                                            TextView heading, TextView intro) {
        var venueIds = venues.stream().map(venue -> venue.id().toUpperCase(java.util.Locale.ROOT))
                .collect(Collectors.toList());
        var input = new InterestRequest(result.primary().name(),
                result.secondary() == null ? null : result.secondary().name(), favoriteIds, venueIds);
        String signature = scope + "|" + input.primary + "|" + input.secondary + "|" + input.favoriteIds + "|" + venueIds;
        var cache = getSharedPreferences("interest_recommendation", MODE_PRIVATE);
        if (signature.equals(cache.getString("signature", ""))) {
            String previous = cache.getString("intro", "");
            if (previous != null && !previous.isEmpty()) {
                heading.setText(R.string.my_ai_recommendations);
                intro.setText(previous);
                return;
            }
        }
        if (signature.equals(requesting)) return;
        requesting = signature;
        new Thread(() -> {
            try (var repository = new Repository(getApplicationContext())) {
                String token = repository.session();
                if (token.isEmpty() || !scope.equals(repository.localFavoriteAccount(token))) return;
                String message = repository.recommendInterest(token, input);
                if (message == null || message.trim().isEmpty()) return;
                cache.edit().putString("signature", signature).putString("intro", message).apply();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || !heading.isAttachedToWindow()) return;
                    heading.setText(R.string.my_ai_recommendations);
                    intro.setText(message);
                });
            } catch (IOException unavailable) {
                // The venue cards and local explanation remain available.
            }
        }, "interest-recommendation").start();
    }

    private void showFavorites() {
        addText(getString(R.string.my_quiz_favorite_scores), com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        int maximum = Arrays.stream(favoriteScores).max().orElse(0);
        if (maximum == 0) {
            addText(getString(R.string.my_quiz_no_favorites), R.style.Feiyi_Copy);
            return;
        }
        addRadar(favoriteScores, maximum);
    }

    private void addRadar(int[] scores, int maximum) {
        int peak = Arrays.stream(scores).max().orElse(0);
        var description = new java.util.StringJoiner("，");
        for (int i = 0; i < scores.length; i++) {
            int level = scores[i] == 0 ? R.string.my_quiz_interest_unshown
                    : scores[i] == peak ? R.string.my_quiz_interest_distinct : R.string.my_quiz_interest_present;
            description.add(getString(R.string.my_quiz_radar_item, getText(LABELS[i]), getText(level)));
        }
        Radar radar = new Radar(this, scores, maximum);
        radar.setContentDescription(description.toString());
        radar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        content.addView(radar, new LinearLayout.LayoutParams(-1, dp(230)));
    }

    private int[] readResult() {
        String value = getSharedPreferences("heritage_interests", MODE_PRIVATE).getString(scope, "");
        if (value == null || !value.matches("[012]{" + InterestQuiz.QUESTIONS.length + "}")) return null;
        int[] answer = new int[value.length()];
        for (int i = 0; i < value.length(); i++) answer[i] = value.charAt(i) - '0';
        return answer;
    }

    private TextView addText(CharSequence value, int appearance) {
        return addText(content, value, appearance);
    }

    private TextView addText(LinearLayout parent, CharSequence value, int appearance) {
        TextView text = new TextView(this);
        TextViewCompat.setTextAppearance(text, appearance);
        text.setText(value);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(text, params);
        return text;
    }

    private MaterialButton addButton(int label, Runnable action) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        content.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putIntArray("choices", choices);
        state.putInt("step", step);
        super.onSaveInstanceState(state);
    }

    private static final class Radar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int[] values;
        private final int maximum;
        private final int outline;
        private final int fill;
        private final int ink;
        private final int labelInk;
        private final String[] labels = new String[LABELS.length];

        Radar(Context context, int[] values, int maximum) {
            super(context);
            this.values = values;
            this.maximum = maximum;
            outline = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline);
            fill = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer);
            ink = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
            labelInk = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
            for (int i = 0; i < labels.length; i++) labels[i] = context.getString(LABELS[i]);
            labels[5] = context.getString(R.string.my_interest_games_short);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.max(0, Math.min(cx - 53 * density, cy - 28 * density));
            paint.setStrokeWidth(density);
            paint.setColor(outline);
            paint.setStyle(Paint.Style.STROKE);
            for (int ring = 1; ring <= 3; ring++) {
                polygon(cx, cy, radius * ring / 3, false);
                canvas.drawPath(path, paint);
            }
            for (int i = 0; i < labels.length; i++) {
                double angle = angle(i);
                canvas.drawLine(cx, cy, cx + radius * (float) Math.cos(angle),
                        cy + radius * (float) Math.sin(angle), paint);
            }
            polygon(cx, cy, radius, true);
            paint.setColor(fill);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(path, paint);
            paint.setColor(ink);
            paint.setStrokeWidth(2 * density);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < values.length; i++) {
                if (values[i] == 0) continue;
                float length = radius * values[i] / maximum;
                float x = cx + length * (float) Math.cos(angle(i));
                float y = cy + length * (float) Math.sin(angle(i));
                canvas.drawCircle(x, y, 3 * density, paint);
            }
            paint.setColor(labelInk);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(12 * density);
            for (int i = 0; i < labels.length; i++) {
                double angle = angle(i);
                float x = cx + (radius + 29 * density) * (float) Math.cos(angle);
                float y = cy + (radius + 14 * density) * (float) Math.sin(angle);
                canvas.drawText(labels[i], x, y - (paint.descent() + paint.ascent()) / 2, paint);
            }
        }

        private void polygon(float cx, float cy, float radius, boolean score) {
            path.reset();
            for (int i = 0; i < values.length; i++) {
                float length = score ? radius * values[i] / maximum : radius;
                float x = cx + length * (float) Math.cos(angle(i));
                float y = cy + length * (float) Math.sin(angle(i));
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
        }

        private double angle(int axis) { return -Math.PI / 2 + axis * Math.PI / 3; }
    }
}
