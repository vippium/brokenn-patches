package app.brokenn.extension.jiohotstar.settings;

import android.animation.LayoutTransition;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

// Hidden settings screen, built in code (no resources); rows persist to "brokenn_prefs".
@SuppressWarnings("unused")
public class BrokennSettingsActivity extends Activity {

    private static final int BG = 0xFF0B0B0F;
    private static final int SURFACE = 0xFF17171E;
    private static final int SURFACE_STROKE = 0xFF26262F;
    private static final int FG = 0xFFF2F2F7;
    private static final int SUBTLE = 0xFF8E8E9A;
    private static final int ACCENT = 0xFFFF5A79;

    /** Used when JioHotstar's own list has not been recorded yet. */
    private static final String DEFAULT_SPEEDS = "0.25,0.5,0.75,1,1.25,1.5,2";

    private static final int PAGE_MAIN = 0;
    private static final int PAGE_PLAYER = 1;
    private static final int PAGE_WATCH = 2;

    private android.graphics.Typeface iconFont;
    private SharedPreferences prefs;

    private android.widget.FrameLayout frame;
    private android.widget.ScrollView scrollView;
    private LinearLayout contentRoot;
    private TextView titleView;
    private TextView brandView;
    private int page = PAGE_MAIN;

    /** True when a setting changed since open, so leaving prompts a restart. */
    private boolean dirty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("brokenn_prefs", MODE_PRIVATE);
        registerBackHandling();

        if (android.os.Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(0x00000000);
            getWindow().setNavigationBarColor(BG);
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        }

        frame = new android.widget.FrameLayout(this);
        frame.setBackgroundColor(BG);

        View glow = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint();
            @Override
            protected void onDraw(android.graphics.Canvas canvas) {
                if (getHeight() <= 0) return;
                paint.setShader(new android.graphics.LinearGradient(
                    0, 0, 0, getHeight(),
                    new int[]{0xFF0F2A48, 0xFF25162D, 0x000B0B0F},
                    null, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            }
        };
        frame.addView(glow, new android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            Math.round(0.5f * getResources().getDisplayMetrics().heightPixels)));

        contentRoot = new LinearLayout(this);
        contentRoot.setOrientation(LinearLayout.VERTICAL);
        contentRoot.setPadding(dp(20), dp(8), dp(20), dp(20));

        final int barHeight = dp(88);
        LinearLayout appBar = new LinearLayout(this);
        appBar.setOrientation(LinearLayout.HORIZONTAL);
        appBar.setGravity(Gravity.CENTER_VERTICAL);
        appBar.setPadding(dp(20), dp(36), dp(20), dp(0));

        ChevronView back = new ChevronView(this, FG, false);
        back.setRotation(90f); // down-pointing V rotated to point left
        android.widget.FrameLayout backHolder = new android.widget.FrameLayout(this);
        backHolder.setPadding(dp(10), dp(10), dp(10), dp(10));
        backHolder.addView(back);
        addRipple(backHolder, true);
        backHolder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                handleBack();
            }
        });
        appBar.addView(backHolder);

        brandView = text("Brokenn", 22, ACCENT, true);
        Typeface introScript = Fonts.introScript(this);
        if (introScript != null) brandView.setTypeface(introScript);
        brandView.setPadding(dp(14), 0, 0, 0);
        appBar.addView(brandView);

        titleView = text(" settings", 16, FG, true);
        appBar.addView(titleView);

        android.widget.FrameLayout.LayoutParams barParams = new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, barHeight);
        barParams.gravity = android.view.Gravity.TOP;
        frame.addView(appBar, barParams);

        // Animate sibling repositioning when a card above expands or collapses.
        LayoutTransition rootTransition = new LayoutTransition();
        rootTransition.enableTransitionType(LayoutTransition.CHANGING);
        rootTransition.setDuration(220);
        contentRoot.setLayoutTransition(rootTransition);

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.addView(contentRoot);
        android.widget.FrameLayout.LayoutParams scrollParams = new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT);
        scrollParams.topMargin = dp(88);
        frame.addView(scrollView, scrollParams);
        setContentView(frame);

        showPage(PAGE_MAIN);
    }

    /** Each feature group lives on its own page, so long lists stay short to scan. */
    private void showPage(final int target) {
        final int previous = page;
        boolean animate = page != target && contentRoot.getChildCount() > 0;
        page = target;
        titleView.setText(pageTitle(target));
        brandView.setVisibility(target == PAGE_MAIN ? View.VISIBLE : View.GONE);

        if (!animate) {
            rebuild(target);
            return;
        }

        // Slide out towards the side the page is leaving, then slide the new one in.
        final int direction = (target == PAGE_MAIN || target < previous) ? -1 : 1;
        contentRoot.animate().cancel();
        contentRoot.animate().alpha(0f).translationX(-direction * dp(16)).setDuration(110)
            .withEndAction(new Runnable() {
                @Override
                public void run() {
                    rebuild(target);
                    contentRoot.setTranslationX(direction * dp(16));
                    contentRoot.animate().alpha(1f).translationX(0f).setDuration(170).start();
                }
            })
            .start();
    }

    private String pageTitle(int target) {
        if (target == PAGE_PLAYER) return "Player components";
        if (target == PAGE_WATCH) return "Watch page tweaks";
        return " settings";
    }

    private void rebuild(int target) {
        LayoutTransition transition = contentRoot.getLayoutTransition();
        contentRoot.setLayoutTransition(null);
        contentRoot.removeAllViews();

        if (target == PAGE_PLAYER) {
            buildPlayerComponents();
        } else if (target == PAGE_WATCH) {
            buildWatchPageTweaks();
        } else {
            buildMain();
        }

        contentRoot.setLayoutTransition(transition);
        scrollView.scrollTo(0, 0);
    }

    private void buildMain() {
        BrokennStatus.load();
        boolean showPlayer = BrokennStatus.hidePlayerButtons;
        boolean showWatch = BrokennStatus.hideWatchPageElements;

        if (showPlayer || showWatch) {
            addStaticHeading(contentRoot, "WATCH PAGE");
            if (showPlayer) {
                LinearLayout playerCard = newCard(contentRoot);
                addNavigationRow(playerCard, "Player components",
                    "Choose which buttons the player shows.", PAGE_PLAYER);
            }
            if (showWatch) {
                LinearLayout watchCard = newCard(contentRoot);
                addNavigationRow(watchCard, "Watch page tweaks",
                    "Choose which tabs and sponsored elements the watch page shows.", PAGE_WATCH);
            }
        }

        if (BrokennStatus.feedFilter) {
            addStaticHeading(contentRoot, "HOME FEED");
            LinearLayout shelvesCard = newCard(contentRoot);
            addFilterRow(shelvesCard);
        }

        if (BrokennStatus.navbar) {
            addStaticHeading(contentRoot, "NAVIGATION");
            LinearLayout navCard = newCard(contentRoot);
            addNavRow(navCard);
        }

        LinearLayout about = addStaticSection(contentRoot, "ABOUT");
        addRow(about, "App version", appVersion());
        addDivider(about);
        addRow(about, "Patches version", BuildConfig.PATCHES_VERSION);
    }

    private void buildPlayerComponents() {
        addStaticHeading(contentRoot, "HIDE PLAYER BUTTONS");
        LinearLayout card = newCard(contentRoot);
        addToggle(card, "Watch Next / Watch More", "Removes the Watch Next button, also on live streams.", "hide_player_watch_next", false, true);
        addToggle(card, "Episodes", "Removes the Episodes button.", "hide_player_episodes", false, true);
        addToggle(card, "Shop", "Removes the Shop / Order Food button.", "hide_player_shop", false, true);
        addToggle(card, "Speed", "Removes the playback speed button.", "hide_player_speed", false, true);
        addToggle(card, "Key Moments", "Removes the Key Moments button.", "hide_player_key_moments", false, true);
        addToggle(card, "Cams", "Removes the multi-cams button.", "hide_player_cams", false, true);
        addToggle(card, "Score", "Removes the score / scorecard button.", "hide_player_score", false, true);
        addToggle(card, "360\u00b0 View", "Removes the 360\u00b0 view button.", "hide_player_360", false, true);
        addToggle(card, "Rate", "Removes the rate button.", "hide_player_rate", false, true);
        addToggle(card, "Next Episode", "Removes the next episode button.", "hide_player_next_episode", false, true);
        addToggle(card, "Back", "Removes the back button from the top bar.", "hide_player_top_back", false, true);
        addToggle(card, "Settings", "Removes the settings gear from the top bar.", "hide_player_top_settings", false, true);
        addToggle(card, "Fullscreen", "Removes the fullscreen / exit fullscreen button from the top bar.", "hide_player_top_fullscreen", false, true);
        addToggle(card, "Lock", "Removes the lock button from the top bar.", "hide_player_top_lock", false, true);
        addToggle(card, "Cast", "Removes the cast button from the top bar.", "hide_player_top_cast", false, true);
        removeTrailingDivider(card);

        if (BrokennStatus.customSpeed || BrokennStatus.doubleTapSkip) {
            addStaticHeading(contentRoot, "PLAYBACK TWEAKS");
            LinearLayout playbackCard = newCard(contentRoot);
            if (BrokennStatus.customSpeed) {
                addSpeedRow(playbackCard);
            }
            if (BrokennStatus.customSpeed && BrokennStatus.doubleTapSkip) {
                addDivider(playbackCard);
            }
            if (BrokennStatus.doubleTapSkip) {
                addSkipRow(playbackCard);
            }
            removeTrailingDivider(playbackCard);
        }
    }

    private void addSkipRow(LinearLayout card) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text("Custom double tap skip", 15, FG, false));
        TextView descText = text(BrokennPrefs.skipSummary(), 12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);
        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSkipDialog();
            }
        });
        addRipple(row, false);
        card.addView(row);
    }

    private void showSkipDialog() {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(SURFACE);
        panel.setCornerRadius(dp(20));
        panel.setStroke(dp(1), SURFACE_STROKE);
        box.setBackground(panel);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, dp(16));

        box.addView(text("Custom double tap skip", 17, FG, true));
        TextView subtitle = text("Drag the slider, or tap \u2212 / + to move one second.",
            12.5f, SUBTLE, false);
        subtitle.setPadding(0, dp(6), 0, dp(10));
        box.addView(subtitle);

        final int[] values = { BrokennPrefs.skipInitial(), BrokennPrefs.skipIncrement() };
        final TextView[] valueViews = new TextView[2];
        final SeekBar[] bars = new SeekBar[2];
        final TextView preview = text("", 13, FG, false);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 2; i++) {
                    if (valueViews[i] != null) valueViews[i].setText(values[i] + "s");
                    if (bars[i] != null) bars[i].setProgress(values[i] - 1);
                }
                preview.setText("1st " + values[0] + "s     2nd " + (values[0] + values[1])
                    + "s     3rd " + (values[0] + 2 * values[1]) + "s");
            }
        };

        addSkipSlider(box, "First tap", "double tap once", 0, values, valueViews, bars, refresh);
        addSkipSlider(box, "Each extra tap", "while the ripple is still showing", 1,
            values, valueViews, bars, refresh);

        LinearLayout previewCard = new LinearLayout(this);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setColor(0xFF0F0F14);
        previewBg.setCornerRadius(dp(14));
        previewBg.setStroke(dp(1), SURFACE_STROKE);
        previewCard.setBackground(previewBg);
        previewCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        previewCard.addView(text("WHAT YOU GET", 10.5f, SUBTLE, true));
        preview.setPadding(0, dp(6), 0, 0);
        previewCard.addView(preview);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.topMargin = dp(14);
        box.addView(previewCard, previewParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.setPadding(0, dp(16), 0, 0);

        TextView reset = text("Reset", 14, SUBTLE, true);
        reset.setPadding(dp(16), dp(10), dp(16), dp(10));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                values[0] = 10;
                values[1] = 10;
                refresh.run();
            }
        });
        buttons.addView(reset);
        buttons.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancel = text("Cancel", 14, SUBTLE, true);
        cancel.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(cancel);

        TextView ok = text("Save", 14, 0xFFFFFFFF, true);
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(ACCENT);
        okBg.setCornerRadius(dp(999));
        ok.setBackground(okBg);
        ok.setPadding(dp(20), dp(10), dp(20), dp(10));
        LinearLayout.LayoutParams okParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okParams.leftMargin = dp(10);
        buttons.addView(ok, okParams);
        box.addView(buttons);

        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BrokennPrefs.setSkipInitial(values[0]);
                BrokennPrefs.setSkipIncrement(values[1]);
                dialog.dismiss();
                rebuild(PAGE_PLAYER);
            }
        });

        dialog.setContentView(box);
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            android.view.WindowManager.LayoutParams params = window.getAttributes();
            params.width = Math.round(340 * getResources().getDisplayMetrics().density);
            window.setAttributes(params);
        }
        dialog.show();
        refresh.run();
    }

    /** A labelled slider with one second steppers on either side, so both hands work. */
    private void addSkipSlider(LinearLayout parent, String label, String hint, final int index,
                               final int[] values, final TextView[] valueViews,
                               final SeekBar[] bars, final Runnable refresh) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(6), 0, 0);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(label, 14, FG, false));
        TextView hintView = text(hint, 11.5f, SUBTLE, false);
        hintView.setPadding(0, dp(1), dp(12), 0);
        labels.addView(hintView);
        header.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        valueViews[index] = text("", 22, ACCENT, true);
        header.addView(valueViews[index]);
        parent.addView(header);

        LinearLayout control = new LinearLayout(this);
        control.setOrientation(LinearLayout.HORIZONTAL);
        control.setGravity(Gravity.CENTER_VERTICAL);
        control.setPadding(0, dp(2), 0, dp(2));

        TextView minus = stepButton("\u2212");
        TextView plus = stepButton("+");
        SeekBar bar = new SeekBar(this);
        bar.setMax(59);
        bars[index] = bar;
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                values[index] = progress + 1;
                if (fromUser) refresh.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                values[index] = Math.max(1, values[index] - 1);
                refresh.run();
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                values[index] = Math.min(60, values[index] + 1);
                refresh.run();
            }
        });

        control.addView(minus);
        control.addView(bar, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        control.addView(plus);
        parent.addView(control);
    }

    private TextView stepButton(String symbol) {
        TextView button = text(symbol, 18, FG, true);
        button.setGravity(Gravity.CENTER);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF23232C);
        background.setCornerRadius(dp(999));
        background.setStroke(dp(1), SURFACE_STROKE);
        button.setBackground(background);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        return button;
    }

    private void addSpeedRow(LinearLayout card) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text("Custom playback speed", 15, FG, false));
        TextView descText = text(speedSummary(), 12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);
        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSpeedDialog();
            }
        });
        addRipple(row, false);
        card.addView(row);
    }

    private String speedSummary() {
        java.util.ArrayList<Float> speeds = BrokennPrefs.customSpeeds();
        if (speeds.isEmpty()) {
            String stock = BrokennPrefs.stockSpeedsRaw();
            return stock.length() == 0 ? "JioHotstar defaults" : "JioHotstar defaults: " + stock;
        }
        return speeds.size() + (speeds.size() == 1 ? " speed" : " speeds");
    }

    private String speedsForEditor() {
        java.util.ArrayList<Float> speeds = BrokennPrefs.customSpeeds();
        if (speeds.isEmpty()) {
            speeds = BrokennPrefs.parseSpeeds(BrokennPrefs.stockSpeedsRaw());
        }
        if (speeds.isEmpty()) {
            speeds = BrokennPrefs.parseSpeeds(DEFAULT_SPEEDS);
        }
        return speedLines(speeds);
    }

    /** The stock JioHotstar list, used by the dialog's Reset button. */
    private String defaultSpeedsText() {
        java.util.ArrayList<Float> speeds = BrokennPrefs.parseSpeeds(BrokennPrefs.stockSpeedsRaw());
        if (speeds.isEmpty()) {
            speeds = BrokennPrefs.parseSpeeds(DEFAULT_SPEEDS);
        }
        return speedLines(speeds);
    }

    private String speedLines(java.util.ArrayList<Float> speeds) {
        StringBuilder text = new StringBuilder();
        for (Float speed : speeds) {
            if (text.length() > 0) text.append('\n');
            text.append(BrokennPrefs.number(speed));
        }
        return text.toString();
    }

    /** One speed per line, ascending in the player. Clearing every line restores the stock menu. */
    private void showSpeedDialog() {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(SURFACE);
        panel.setCornerRadius(dp(20));
        panel.setStroke(dp(1), SURFACE_STROKE);
        box.setBackground(panel);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, dp(16));

        box.addView(text("Custom playback speed", 17, FG, true));
        TextView subtitle = text(
            "One speed per line, anything from 0.25 to 10. Empty means the JioHotstar default menu.",
            12.5f, SUBTLE, false);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        box.addView(subtitle);

        final EditText input = new EditText(this);
        input.setText(speedsForEditor());
        input.setGravity(Gravity.TOP);
        input.setMinLines(8);
        input.setMaxLines(14);
        input.setTextColor(FG);
        input.setHintTextColor(SUBTLE);
        input.setHint("0.25\n0.5\n0.75\n1\n1.5\n2");
        input.setTextSize(14f);
        // A text type, not TYPE_CLASS_NUMBER: numeric input is single line (no Enter) on many IMEs
        // and some of them do not offer the decimal separator here.
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        GradientDrawable field = new GradientDrawable();
        field.setColor(0xFF0F0F14);
        field.setCornerRadius(dp(12));
        field.setStroke(dp(1), SURFACE_STROKE);
        input.setBackground(field);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.addView(input, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.setPadding(0, dp(16), 0, 0);

        TextView reset = text("Reset", 14, SUBTLE, true);
        reset.setPadding(dp(16), dp(10), dp(16), dp(10));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                input.setText(defaultSpeedsText());
                input.setSelection(input.getText().length());
            }
        });
        buttons.addView(reset);

        View spacer = new View(this);
        buttons.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancel = text("Cancel", 14, SUBTLE, true);
        cancel.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(cancel);

        TextView ok = text("Save", 14, 0xFFFFFFFF, true);
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(ACCENT);
        okBg.setCornerRadius(dp(999));
        ok.setBackground(okBg);
        ok.setPadding(dp(20), dp(10), dp(20), dp(10));
        LinearLayout.LayoutParams okParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okParams.leftMargin = dp(10);
        buttons.addView(ok, okParams);
        box.addView(buttons);

        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                java.util.ArrayList<Float> speeds =
                    BrokennPrefs.parseSpeedLines(input.getText().toString());
                BrokennPrefs.setCustomSpeeds(speeds);
                dialog.dismiss();
                rebuild(PAGE_PLAYER);
            }
        });

        dialog.setContentView(box);
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            android.view.WindowManager.LayoutParams params = window.getAttributes();
            params.width = Math.round(320 * getResources().getDisplayMetrics().density);
            window.setAttributes(params);
        }
        dialog.show();
    }

    private void buildWatchPageTweaks() {
        addStaticHeading(contentRoot, "HIDE WATCH PAGE TABS");
        LinearLayout card = newCard(contentRoot);
        addToggle(card, "For You", "Hides the For You tab.", "hide_tab_for_you", false, true);
        addToggle(card, "Jeeto", "Hides the Jeeto tab.", "hide_tab_jeeto", false, true);
        addToggle(card, "Memes", "Hides the Memes tab.", "hide_tab_memes", false, true);
        addToggle(card, "Live Chat", "Hides the live chat tab.", "hide_tab_live_chat", false, true);
        addToggle(card, "Scorecard", "Hides the Scorecard tab.", "hide_tab_scorecard", false, true);
        addToggle(card, "Commentary", "Hides the Commentary tab.", "hide_tab_commentary", false, true);
        addToggle(card, "Stats", "Hides the Stats tab.", "hide_tab_stats", false, true);
        addToggle(card, "Players", "Hides the Players tab.", "hide_tab_players", false, true);
        addToggle(card, "Key Moments", "Hides the Key Moments tab.", "hide_tab_key_moments", false, true);
        addToggle(card, "Cams", "Hides the Cams tab.", "hide_tab_cams", false, true);
        addToggle(card, "Brand tabs", "Hides sponsored brand tabs.", "hide_brand_tabs", false, true);
        addToggle(card, "Sponsored pills", "Hides floating sponsored pills.", "hide_sponsored_pills", false, true);
        removeTrailingDivider(card);
    }

    private void addNavigationRow(LinearLayout card, String label, String description, final int target) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);

        TextView labelText = text(label, 15, FG, false);
        labels.addView(labelText);

        TextView descText = text(description, 12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);

        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ChevronView chevron = new ChevronView(this, SUBTLE, false);
        chevron.setRotation(-90f); // down-pointing V rotated to point right
        row.addView(chevron);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(target);
            }
        });

        addRipple(row, false);
        card.addView(row);
    }

    private void addStaticHeading(LinearLayout parent, String heading) {
        TextView headingView = text(heading, 12, ACCENT, true);
        headingView.setLetterSpacing(0.12f);
        headingView.setPadding(dp(4), dp(16), 0, dp(8));
        parent.addView(headingView);
    }

    private LinearLayout addStaticSection(LinearLayout parent, String heading) {
        TextView headingView = text(heading, 12, ACCENT, true);
        headingView.setLetterSpacing(0.12f);
        headingView.setPadding(dp(4), dp(16), 0, dp(8));
        parent.addView(headingView);

        LinearLayout card = newCard(parent);
        return card;
    }

    private void removeTrailingDivider(LinearLayout card) {
        int n = card.getChildCount();
        if (n > 0 && card.getChildAt(n - 1).getClass() == View.class) {
            card.removeViewAt(n - 1);
        }
    }

    private void addDivider(LinearLayout card) {
        View divider = new View(this);
        divider.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        params.setMargins(dp(20), 0, dp(20), 0);
        card.addView(divider, params);
    }

    private LinearLayout newCard(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBackground());
        // Rows pad themselves so ripples fill the card; the outline must be opaque or clipping is refused.
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            card.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
                    outline.setAlpha(1f);
                }
            });
            card.setClipToOutline(true);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        parent.addView(card, params);
        return card;
    }

    private GradientDrawable cardBackground() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(0x9E17171E);
        drawable.setCornerRadius(dp(16));
        drawable.setStroke(dp(1), 0x2EFFFFFF);
        return drawable;
    }

    private void addRow(LinearLayout card, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        TextView labelText = text(label, 14, FG, false);
        row.addView(labelText, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueText = text(value, 13, SUBTLE, false);
        row.addView(valueText);
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (clipboard != null) {
                    android.content.ClipData clip =
                        android.content.ClipData.newPlainText("Brokenn", value);
                    // Sensitive: skips Android 13+'s own clipboard chip.
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        android.os.PersistableBundle extras = new android.os.PersistableBundle();
                        extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                        clip.getDescription().setExtras(extras);
                    }
                    clipboard.setPrimaryClip(clip);
                }
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                android.widget.Toast.makeText(BrokennSettingsActivity.this,
                    label + " copied", android.widget.Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        addRipple(row, false);
        card.addView(row);
    }

    private void addToggle(LinearLayout card, String label, String description, final String key, boolean def) {
        addToggle(card, label, description, key, def, false);
    }

    /** live=true: the hook re-reads the pref on every render, so no restart is needed. */
    private void addToggle(LinearLayout card, String label, String description, final String key,
                           boolean def, final boolean live) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(10), dp(20), dp(10));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);

        TextView labelText = text(label, 15, FG, false);
        labels.addView(labelText);

        TextView descText = text(description, 12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);

        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final ToggleView toggle = new ToggleView(this, prefs.getBoolean(key, def));
        toggle.setChangeListener(new ToggleView.OnChange() {
            @Override
            public void onChange(boolean isChecked) {
                prefs.edit().putBoolean(key, isChecked).apply();
                if (!live) dirty = true;
            }
        });
        row.addView(toggle);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle.toggle();
            }
        });

        addRipple(row, false);
        card.addView(row);
    }

    private void addFilterRow(LinearLayout card) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView labelText = text("Feed filter", 15, FG, false);
        labels.addView(labelText);
        TextView descText = text("List tray titles to filter, separated by new lines.", 12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);
        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView valueText = text(filterSummary(), 13, SUBTLE, false);
        row.addView(valueText);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFeedFilterDialog(valueText);
            }
        });
        addRipple(row, false);
        card.addView(row);
    }

    private String filterSummary() {
        String raw = prefs.getString("hidden_shelves", "").trim();
        if (raw.length() == 0) return "None";
        int n = 0;
        for (String line : raw.split("\n")) {
            if (line.trim().length() > 0) n++;
        }
        return n + (n == 1 ? " tray" : " trays");
    }

    private void showFeedFilterDialog(final TextView valueText) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(SURFACE);
        panel.setCornerRadius(dp(20));
        panel.setStroke(dp(1), SURFACE_STROKE);
        box.setBackground(panel);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, dp(16));

        TextView title = text("Feed filter", 17, FG, true);
        box.addView(title);

        TextView subtitle = text("Trays to hide from the home feed — one title per line.",
            12.5f, SUBTLE, false);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        box.addView(subtitle);

        final EditText input = new EditText(this);
        input.setText(prefs.getString("hidden_shelves", ""));
        input.setGravity(Gravity.TOP);
        input.setMinLines(4);
        input.setMaxLines(10);
        input.setTextColor(FG);
        input.setHintTextColor(SUBTLE);
        input.setHint("Top 10\nContinue Watching");
        input.setTextSize(13.5f);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        GradientDrawable field = new GradientDrawable();
        field.setColor(0xFF0F0F14);
        field.setCornerRadius(dp(12));
        field.setStroke(dp(1), SURFACE_STROKE);
        input.setBackground(field);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.addView(input, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        buttons.setPadding(0, dp(16), 0, 0);

        TextView cancel = text("Cancel", 14, SUBTLE, true);
        cancel.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(cancel);

        TextView ok = text("OK", 14, 0xFFFFFFFF, true);
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(ACCENT);
        okBg.setCornerRadius(dp(999));
        ok.setBackground(okBg);
        ok.setPadding(dp(20), dp(10), dp(20), dp(10));
        LinearLayout.LayoutParams okParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okParams.leftMargin = dp(10);
        buttons.addView(ok, okParams);
        box.addView(buttons);

        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit().putString("hidden_shelves",
                    input.getText().toString().trim()).apply();
                valueText.setText(filterSummary());
                dirty = true;
                dialog.dismiss();
            }
        });

        dialog.setContentView(box);
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            android.view.WindowManager.LayoutParams params = window.getAttributes();
            params.width = Math.round(320 * getResources().getDisplayMetrics().density);
            window.setAttributes(params);
        }
        dialog.show();
    }

    /** Patches read preferences only on reassembly, so offer a restart on leave. */
    @Override
    @android.annotation.SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        handleBack();
    }

    private void handleBack() {
        if (page != PAGE_MAIN) {
            showPage(PAGE_MAIN);
            return;
        }
        if (!dirty) {
            finish();
            return;
        }
        dirty = false;
        showRestartDialog();
    }

    private void registerBackHandling() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            new android.window.OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    handleBack();
                }
            });
    }

    /** Restart prompt in the app's own AlertDialog so it matches the system look. */
    private void showRestartDialog() {
        new android.app.AlertDialog.Builder(this)
            .setTitle("Restart needed")
            .setMessage("Changes apply after the app restarts.")
            .setPositiveButton("Restart now", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface dialog, int which) {
                    restartApp();
                }
            })
            .setNegativeButton("Later", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface dialog, int which) {
                    finish();
                }
            })
            .show();
    }

    private void restartApp() {
        finishAffinity();
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(launch);
        }
        Runtime.getRuntime().exit(0);
    }

    private void addBody(LinearLayout card, String message) {
        TextView view = text(message, 14, SUBTLE, false);
        view.setLineSpacing(dp(2), 1.0f);
        view.setPadding(dp(4), dp(12), dp(4), dp(12));
        card.addView(view);
    }

    private static final class ChevronView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int sizePx;

        ChevronView(android.content.Context context, int color, boolean expanded) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            sizePx = Math.round(18 * density);
            paint.setColor(color);
            paint.setStrokeWidth(2f * density);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setRotation(expanded ? 180f : 0f);
        }

        void setUp(boolean up) {
            animate().rotation(up ? 180f : 0f).setDuration(200).start();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(
                android.view.View.resolveSize(sizePx, widthSpec),
                android.view.View.resolveSize(sizePx, heightSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float half = sizePx * 0.26f;
            Path path = new Path();
            path.moveTo(cx - half, cy - half * 0.55f);
            path.lineTo(cx, cy + half * 0.55f);
            path.lineTo(cx + half, cy - half * 0.55f);
            canvas.drawPath(path, paint);
        }
    }

    private final class ToggleView extends View {
        interface OnChange { void onChange(boolean checked); }

        private static final int FILL_OFF = 0xFF23232B;
        private static final int OUTLINE = 0xFF6A6A75;
        private static final int ICON_OFF = 0xFF8E8E9A;
        private static final int ICON_ON = 0xFFFFFFFF;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int trackOn = ACCENT;
        private final int sizePx;
        private final int strokePx;
        private final int iconPx;
        private float progress;     // 0 = off, 1 = on (circle colour)
        private float iconProgress; // 0..1 entrance of the current glyph
        private boolean checked;
        private boolean showCheck;
        private ValueAnimator animator;
        private OnChange changeListener;

        ToggleView(android.content.Context context, boolean initial) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            sizePx = Math.round(18 * density);
            strokePx = Math.round(2 * density);
            iconPx = Math.round(3 * density);
            checked = initial;
            showCheck = initial;
            progress = initial ? 1f : 0f;
            iconProgress = 1f;
        }

        void setChangeListener(OnChange listener) {
            changeListener = listener;
        }

        void toggle() {
            setChecked(!checked, true);
        }

        void setChecked(boolean value, boolean animate) {
            if (value == checked) return;
            checked = value;
            showCheck = value;
            iconProgress = 0f;
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (changeListener != null) changeListener.onChange(value);
            final float startProgress = progress;
            final float target = value ? 1f : 0f;
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(animate ? 220 : 0);
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                
                public void onAnimationUpdate(ValueAnimator animation) {
                    float t = (Float) animation.getAnimatedValue();
                    progress = startProgress + (target - startProgress) * t;
                    iconProgress = t;
                    invalidate();
                }
            });
            animator.start();
        }

        
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(
                android.view.View.resolveSize(sizePx, widthSpec),
                android.view.View.resolveSize(sizePx, heightSpec));
        }

        
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = sizePx / 2f;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(lerpColor(FILL_OFF, trackOn, progress));
            canvas.drawCircle(cx, cy, radius, paint);
            if (progress < 1f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(strokePx);
                paint.setColor(OUTLINE);
                paint.setAlpha(Math.round(255 * (1f - progress)));
                canvas.drawCircle(cx, cy, radius - strokePx / 2f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(255);
            }

            float scale = 0.5f + 0.5f * iconProgress;
            float rotation = (showCheck ? -90f : 90f) * (1f - iconProgress);
            paint.setStrokeWidth(strokePx);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(showCheck ? ICON_ON : ICON_OFF);
            canvas.save();
            canvas.rotate(rotation, cx, cy);
            canvas.scale(scale, scale, cx, cy);
            if (showCheck) {
                canvas.drawLine(cx - iconPx, cy, cx - iconPx * 0.25f, cy + iconPx * 0.75f, paint);
                canvas.drawLine(cx - iconPx * 0.25f, cy + iconPx * 0.75f, cx + iconPx, cy - iconPx * 0.75f, paint);
            } else {
                canvas.drawLine(cx - iconPx, cy - iconPx, cx + iconPx, cy + iconPx, paint);
                canvas.drawLine(cx - iconPx, cy + iconPx, cx + iconPx, cy - iconPx, paint);
            }
            canvas.restore();
        }

        private int lerpColor(int from, int to, float t) {
            int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
            int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
            int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    private TextView text(String value, float sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "unknown";
        }
    }

    /** Ripple press feedback: rectangular for rows (card clips it), oval for buttons. */
    private void addRipple(View view, boolean oval) {
        if (android.os.Build.VERSION.SDK_INT < 21) return;
        GradientDrawable mask = new GradientDrawable();
        if (oval) {
            mask.setShape(GradientDrawable.OVAL);
        }
        mask.setColor(0xFFFFFFFF);
        android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x2EFFFFFF), null, mask);
        view.setBackground(ripple);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }


    private static final int NAV_ROW_HEIGHT_DP = 52;

    /** Settings row that opens the tab order editor. */
    private void addNavRow(LinearLayout card) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView labelText = text("Navigation bar", 15, FG, false);
        labels.addView(labelText);
        TextView descText = text("Reorder or hide bottom tabs. Open the app once to detect tabs.",
            12, SUBTLE, false);
        descText.setPadding(0, dp(1), dp(12), 0);
        labels.addView(descText);
        row.addView(labels, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView valueText = text(navSummary(), 13, SUBTLE, false);
        row.addView(valueText);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNavOrderDialog(valueText);
            }
        });
        addRipple(row, false);
        card.addView(row);
    }

    private String navSummary() {
        String layout = prefs == null ? null : prefs.getString("nav_tab_layout", null);
        if (layout == null || layout.trim().length() == 0) return "Default";
        int visible = 0;
        for (String part : layout.split("\\|")) {
            if (part.endsWith(":1")) visible++;
        }
        return visible + " tabs · custom";
    }

    /** Drag-and-drop editor: reorder tabs, eye toggle per tab, live navbar preview. */
    private void showNavOrderDialog(final TextView valueText) {
        final SharedPreferences p = prefs;
        final String discovered = p == null ? null : p.getString("nav_items_discovered", null);
        if (discovered == null || discovered.trim().length() == 0) {
            new android.app.AlertDialog.Builder(this)
                    .setMessage("Open the app's home screen once, then come back \u2014 the tab "
                            + "list is detected from the running app.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        final java.util.LinkedHashMap<String, Boolean> saved = new java.util.LinkedHashMap<>();
        String layout = p.getString("nav_tab_layout", null);
        if (layout != null) {
            for (String part : layout.split("\\|")) {
                int sep = part.lastIndexOf(':');
                if (sep <= 0) continue;
                saved.put(part.substring(0, sep).trim(),
                    !part.substring(sep + 1).trim().equals("0"));
            }
        }

        // Icon glyphs captured from the running app (title -> codepoint).
        final java.util.HashMap<String, Integer> glyphs = new java.util.HashMap<>();
        String glyphData = p.getString("nav_item_glyphs", null);
        if (glyphData != null) {
            for (String entry : glyphData.split("\u0002")) {
                int sep = entry.indexOf('\u0001');
                if (sep <= 0) continue;
                try {
                    glyphs.put(entry.substring(0, sep),
                        Integer.parseInt(entry.substring(sep + 1)));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        final android.graphics.Typeface iconFont = navIconTypeface();

        // Visible tabs: saved order first, then newly discovered ones. Hidden tabs come
        // from the saved layout (they are removed from the rendered list) and stay
        // listed here, dimmed, so they can be re-enabled.
        final java.util.ArrayList<String[]> tabs = new java.util.ArrayList<>();
        java.util.LinkedHashMap<String, Boolean> remaining = new java.util.LinkedHashMap<>();
        for (String entry : discovered.split("\u0002")) {
            String tabTitle = entry.trim();
            if (tabTitle.length() > 0) remaining.put(tabTitle, Boolean.TRUE);
        }
        for (java.util.Map.Entry<String, Boolean> e : saved.entrySet()) {
            String id = e.getKey();
            boolean visible = !Boolean.FALSE.equals(e.getValue());
            if (remaining.containsKey(id)) {
                remaining.remove(id);
                // Hidden tabs stay listed (dimmed) even though the running app no
                // longer renders them, so they can always be re-enabled.
                tabs.add(new String[]{id, id, visible ? "1" : "0"});
            } else if (!visible) {
                tabs.add(new String[]{id, id, "0"});
            }
        }
        for (String id : remaining.keySet()) {
            tabs.add(new String[]{id, id, "1"});
        }
        if (tabs.isEmpty()) {
            dialogNothing();
            return;
        }

        final java.util.HashSet<String> hidden = new java.util.HashSet<>();
        for (String[] tab : tabs) {
            if (tab[2].equals("0")) hidden.add(tab[0]);
        }

        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setPadding(dp(14), dp(24), dp(14), dp(24));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(SURFACE);
        panel.setCornerRadius(dp(24));
        panel.setStroke(dp(1), SURFACE_STROKE);
        box.setBackground(panel);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, dp(12));

        TextView title = text("Navigation bar", 18, FG, true);
        box.addView(title);
        TextView subtitle = text("Hold \u2261 and drag to reorder. Tap the eye to hide a tab.",
            12.5f, SUBTLE, false);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        box.addView(subtitle);

        final LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setColor(0xFF0B0B10);
        previewBg.setCornerRadius(dp(16));
        previewBg.setStroke(dp(2), 0xFF5A5A68, dp(6), dp(5));
        preview.setBackground(previewBg);
        preview.setPadding(dp(6), dp(9), dp(6), dp(9));
        box.addView(preview, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
        TextView previewGap = new TextView(this);
        previewGap.setPadding(0, dp(12), 0, 0);
        box.addView(previewGap);

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        final Runnable updatePreview = new Runnable() {
            @Override
            public void run() {
                preview.removeAllViews();
                preview.setGravity(Gravity.CENTER_VERTICAL);
                int shown = 0;
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    String id = (String) child.getTag();
                    if (hidden.contains(id)) continue;
                    LinearLayout column = new LinearLayout(BrokennSettingsActivity.this);
                    column.setOrientation(LinearLayout.VERTICAL);
                    column.setGravity(Gravity.CENTER_HORIZONTAL);
                    column.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    Integer code = glyphs.get(id);
                    TextView iconView = new TextView(BrokennSettingsActivity.this);
                    if (code != null && iconFont != null) {
                        iconView.setText(new String(Character.toChars(code)));
                        iconView.setTypeface(iconFont);
                        iconView.setTextSize(20);
                        iconView.setTextColor(shown == 0 ? ACCENT : 0xFF9A9AA6);
                    } else {
                        iconView.setText("\u25CF");
                        iconView.setTextSize(9);
                        iconView.setTextColor(shown == 0 ? ACCENT : 0xFF9A9AA6);
                    }
                    iconView.setGravity(Gravity.CENTER);
                    column.addView(iconView);
                    TextView label = new TextView(BrokennSettingsActivity.this);
                    label.setText(id);
                    label.setTextSize(9.5f);
                    label.setTextColor(shown == 0 ? FG : 0xFF9A9AA6);
                    label.setGravity(Gravity.CENTER);
                    column.addView(label);
                    preview.addView(column, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    shown++;
                }
                if (shown == 0) {
                    TextView empty = new TextView(BrokennSettingsActivity.this);
                    empty.setText("All tabs hidden");
                    empty.setTextSize(11);
                    empty.setTextColor(SUBTLE);
                    empty.setGravity(Gravity.CENTER);
                    preview.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                }
            }
        };

        final ScrollView scroller = new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(list, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int maxH = dp(NAV_ROW_HEIGHT_DP + 4) * Math.min(tabs.size(), 6) + dp(6);
        box.addView(scroller, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        final java.util.LinkedHashMap<String, android.widget.ImageView> eyes =
            new java.util.LinkedHashMap<>();
        final Runnable refreshEyes = new Runnable() {
            @Override
            public void run() {
                int visible = 0;
                for (String id : eyes.keySet()) {
                    if (!hidden.contains(id)) visible++;
                }
                for (java.util.Map.Entry<String, android.widget.ImageView> e : eyes.entrySet()) {
                    boolean shown = !hidden.contains(e.getKey());
                    // The last visible tab can't be hidden: its eye reads as disabled.
                    e.getValue().setAlpha(shown && visible <= 1 ? 0.28f : 1f);
                }
            }
        };

        for (String[] tab : tabs) {
            list.addView(navDialogRow(list, scroller, preview, updatePreview,
                tab[0], glyphs.get(tab[0]), iconFont, tab[2].equals("0"), hidden,
                eyes, refreshEyes));
        }
        updatePreview.run();
        refreshEyes.run();

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.setPadding(0, dp(14), 0, 0);

        TextView reset = text("Reset", 14, SUBTLE, true);
        reset.setPadding(dp(16), dp(10), dp(16), dp(10));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (p != null) p.edit().remove("nav_tab_layout").apply();
                valueText.setText(navSummary());
                dirty = true;
                dialog.dismiss();
            }
        });
        buttons.addView(reset);

        TextView spacer = new TextView(this);
        buttons.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancel = text("Cancel", 14, SUBTLE, true);
        cancel.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(cancel);

        TextView save = text("Save", 14, ACCENT, true);
        save.setPadding(dp(16), dp(10), dp(16), dp(10));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    String id = (String) child.getTag();
                    boolean visible = !hidden.contains(id);
                    if (sb.length() > 0) sb.append('|');
                    sb.append(id).append(':').append(visible ? '1' : '0');
                }
                if (p != null) p.edit().putString("nav_tab_layout", sb.toString()).apply();
                valueText.setText(navSummary());
                dirty = true;
                dialog.dismiss();
            }
        });
        buttons.addView(save);
        box.addView(buttons);

        frame.addView(box, new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(frame);
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(null);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void dialogNothing() {
        new android.app.AlertDialog.Builder(this)
                .setMessage("No tabs detected yet.")
                .setPositiveButton("OK", null)
                .show();
    }

    /** The app's icon font used by the bottom bar glyphs. */
    private android.graphics.Typeface navIconTypeface() {
        try {
            android.graphics.Typeface cached = iconFont;
            if (cached != null) return cached;
            int id = getResources().getIdentifier("soul_icons", "font", getPackageName());
            if (id == 0) return null;
            cached = getResources().getFont(id);
            iconFont = cached;
            return cached;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * One draggable row: \u2261 handle, icon glyph, name, eye toggle. Hidden rows stay
     * listed, dimmed. Drag follows the finger and swaps rows as they cross neighbors.
     */
    private LinearLayout navDialogRow(final LinearLayout list, final ScrollView scroller,
                                      final LinearLayout preview, final Runnable updatePreview,
                                      final String id, Integer glyph,
                                      final android.graphics.Typeface iconFont,
                                      boolean hidden, final java.util.HashSet<String> hiddenSet,
                                      final java.util.LinkedHashMap<String, android.widget.ImageView> eyes,
                                      final Runnable refreshEyes) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable rowBg = new android.graphics.drawable.GradientDrawable();
        rowBg.setColor(0xFF101017);
        rowBg.setCornerRadius(dp(14));
        row.setBackground(rowBg);
        row.setPadding(dp(4), 0, dp(8), 0);
        row.setTag(id);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(NAV_ROW_HEIGHT_DP));
        rowLp.topMargin = dp(4);
        row.setLayoutParams(rowLp);

        final TextView handle = text("\u2261", 22, SUBTLE, false);
        handle.setPadding(dp(6), 0, dp(6), 0);
        handle.setGravity(Gravity.CENTER);
        row.addView(handle, new LinearLayout.LayoutParams(dp(44), dp(NAV_ROW_HEIGHT_DP)));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.HORIZONTAL);
        center.setGravity(Gravity.CENTER);
        TextView iconView = new TextView(this);
        if (glyph != null && iconFont != null) {
            iconView.setText(new String(Character.toChars(glyph)));
            iconView.setTypeface(iconFont);
            iconView.setTextSize(19);
            iconView.setTextColor(0xFF9A9AA6);
        } else {
            iconView.setText("\u25CF");
            iconView.setTextSize(8);
            iconView.setTextColor(SUBTLE);
        }
        iconView.setGravity(Gravity.CENTER);
        center.addView(iconView);
        final TextView nameView = text(id, 15, FG, false);
        nameView.setPadding(dp(8), 0, 0, 0);
        center.addView(nameView);
        row.addView(center, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        final android.widget.ImageView eye = new android.widget.ImageView(this);
        eye.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        eye.setImageDrawable(EyeIcon.show(this, SUBTLE));
        eye.setPadding(dp(11), dp(17), dp(11), dp(17));
        eye.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nowHidden = hiddenSet.contains(id);
                if (nowHidden) {
                    hiddenSet.remove(id);
                    eye.setImageDrawable(EyeIcon.show(BrokennSettingsActivity.this, SUBTLE));
                    nameView.setAlpha(1f);
                    row.setAlpha(1f);
                } else {
                    int visible = 0;
                    for (String other : eyes.keySet()) {
                        if (!hiddenSet.contains(other)) visible++;
                    }
                    if (visible <= 1) {
                        android.widget.Toast.makeText(BrokennSettingsActivity.this,
                            "At least one button must stay in the navigation bar.",
                            android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    hiddenSet.add(id);
                    eye.setImageDrawable(EyeIcon.hide(BrokennSettingsActivity.this, SUBTLE));
                    nameView.setAlpha(0.45f);
                    row.setAlpha(0.75f);
                }
                row.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                updatePreview.run();
                refreshEyes.run();
            }
        });
        row.addView(eye, new LinearLayout.LayoutParams(dp(40), dp(NAV_ROW_HEIGHT_DP)));
        eyes.put(id, eye);
        if (hidden) {
            eye.setImageDrawable(EyeIcon.hide(BrokennSettingsActivity.this, SUBTLE));
            nameView.setAlpha(0.45f);
            row.setAlpha(0.75f);
        }

        // Drag: the grabbed row glides with the finger while the other rows slide out
        // of the way (LayoutTransition animates them); a swap fires when the floating
        // row's center crosses a neighbor's slot.
        handle.setOnTouchListener(new View.OnTouchListener() {
            float downRawY;
            int startIndex;
            boolean dragging;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent event) {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        scroller.requestDisallowInterceptTouchEvent(true);
                        list.setLayoutTransition(null);
                        downRawY = event.getRawY();
                        startIndex = list.indexOfChild(row);
                        dragging = false;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dy = event.getRawY() - downRawY;
                        if (!dragging && Math.abs(dy) < dp(6)) return true;
                        dragging = true;
                        int stride = dp(NAV_ROW_HEIGHT_DP + 4);
                        int count = list.getChildCount();
                        int cur = list.indexOfChild(row);
                        if (cur < 0) return true;
                        // Visual top = startIndex * stride + dy, and after every swap the
                        // row's layout slot is "cur" - so the translation has to carry the
                        // slot difference, otherwise the row drifts a full slot per swap
                        // and ends up clipped out of the list.
                        float translation = (startIndex - cur) * stride + dy;
                        float minT = -cur * stride;
                        float maxT = (count - 1 - cur) * stride;
                        translation = Math.max(minT, Math.min(maxT, translation));
                        row.setTranslationY(translation);
                        float center = cur * stride + translation + row.getHeight() / 2f;
                        int target = Math.max(0, Math.min(count - 1,
                            (int) (center / stride)));
                        if (target != cur) {
                            // Move the displaced neighbor into the dragged row's old
                            // slot: the dragged row itself is never detached, so its
                            // touch stream survives and the drag continues. Every other
                            // row glides to its new slot with a short translation anim.
                            // Move the crossed rows one slot at a time: moving only the
                            // final target would leave the rows in between in their old
                            // relative order, so a fast drag could save a different order
                            // than the one under the finger. The dragged row itself is
                            // never detached, so its touch stream survives the whole drag.
                            int n = list.getChildCount();
                            int[] oldSlots = new int[n];
                            for (int i = 0; i < n; i++) oldSlots[i] = i;
                            int step = target > cur ? 1 : -1;
                            int at = cur;
                            while (at != target) {
                                int next = at + step;
                                if (next < 0 || next >= n) break;
                                View other = list.getChildAt(next);
                                list.removeView(other);
                                list.addView(other, at);
                                at = list.indexOfChild(row);
                                if (at < 0) break;
                            }
                            for (int i = 0; i < n; i++) {
                                View child = list.getChildAt(i);
                                if (child == row) continue;
                                child.animate().cancel();
                                int delta = oldSlots[i] - i;
                                if (delta != 0) {
                                    child.setTranslationY(delta * stride);
                                    child.animate().translationY(0)
                                        .setDuration(140).start();
                                }
                            }
                            // Re-derive the translation for the row's new slot so it
                            // stays exactly under the finger.
                            int cur2 = list.indexOfChild(row);
                            if (cur2 >= 0) {
                                float t2 = (startIndex - cur2) * stride + dy;
                                float lo = -cur2 * stride;
                                float hi = (count - 1 - cur2) * stride;
                                row.setTranslationY(Math.max(lo, Math.min(hi, t2)));
                            }
                            row.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                            updatePreview.run();
                        }
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        scroller.requestDisallowInterceptTouchEvent(false);
                        row.setTranslationY(0);
                        dragging = false;
                        return true;
                }
                return false;
            }
        });
        return row;
    }

}
