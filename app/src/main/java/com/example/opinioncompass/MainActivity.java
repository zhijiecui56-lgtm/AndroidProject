package com.example.opinioncompass;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.io.IOException;
import java.util.Locale;

public final class MainActivity extends ComponentActivity {
    private static final int BG = Color.rgb(244, 246, 242);
    private static final int INK = Color.rgb(30, 45, 41);
    private static final int MUTED = Color.rgb(78, 99, 92);
    private static final int GREEN = Color.rgb(20, 105, 91);
    private static final int PALE = Color.rgb(223, 238, 232);
    private static final int GOLD = Color.rgb(195, 124, 58);
    private static final int NEUTRAL = Color.rgb(120, 133, 127);
    private static final int TRACK = Color.rgb(227, 233, 228);
    private static final int UNANSWERED = 9;
    private static final String[] OPTIONS = {"强烈同意", "同意", "中立／不确定", "反对", "强烈反对"};

    private Compass compass;
    private Screen screen = Screen.HOME;
    private LinearLayout content;
    private int[] questions;
    private int[] answers;
    private int position;
    private double[] scores;
    private int distributionAxis;
    private boolean fromResult;

    private enum Screen { HOME, QUIZ, RESULT, DISTRIBUTION }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            compass = new Compass(this);
        } catch (IOException | JSONException error) {
            android.util.Log.e("OpinionCompass", "Cannot load scoring model", error);
            startPage();
            heading("无法载入测试");
            paragraph("请重新安装应用后再试。");
            return;
        }
        if (state != null) {
            screen = Screen.valueOf(state.getString("screen", Screen.HOME.name()));
            questions = state.getIntArray("questions");
            answers = state.getIntArray("answers");
            position = state.getInt("position");
            scores = state.getDoubleArray("scores");
            distributionAxis = state.getInt("distributionAxis");
            fromResult = state.getBoolean("fromResult");
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                navigateBack();
            }
        });
        render();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("screen", screen.name());
        out.putIntArray("questions", questions);
        out.putIntArray("answers", answers);
        out.putInt("position", position);
        out.putDoubleArray("scores", scores);
        out.putInt("distributionAxis", distributionAxis);
        out.putBoolean("fromResult", fromResult);
    }

    private void navigateBack() {
        switch (screen) {
            case QUIZ:
                if (position > 0) {
                    position--;
                    render();
                    return;
                }
                open(Screen.HOME);
                return;
            case DISTRIBUTION:
                open(fromResult ? Screen.RESULT : Screen.HOME);
                return;
            case RESULT:
                open(Screen.HOME);
                return;
            default:
                finish();
        }
    }

    private void open(Screen target) {
        screen = target;
        render();
    }

    private void render() {
        startPage();
        switch (screen) {
            case HOME:
                showHome();
                break;
            case QUIZ:
                showQuestion();
                break;
            case RESULT:
                showResult();
                break;
            case DISTRIBUTION:
                showDistribution();
                break;
        }
    }

    private void showHome() {
        heading("观点罗盘");
        paragraph("用 20 道随机题探索你的五轴观点倾向。答完可查看参考标签和本机测试分布。");
        button(content, "开始测试", true, () -> {
            questions = Compass.drawQuestions();
            answers = new int[questions.length];
            java.util.Arrays.fill(answers, UNANSWERED);
            position = 0;
            scores = null;
            open(Screen.QUIZ);
        });
        button(content, "查看测试分布", false, () -> openDistribution(false));
        paragraph("题型为观点选择，共 " + compass.profileCount() + " 个参考标签。");
    }

    private void showQuestion() {
        heading("第 " + (position + 1) + " 题 / " + questions.length);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(questions.length);
        progress.setProgress(position + 1);
        add(content, progress, 12, 4);

        TextView statement = text(Compass.statement(questions[position]), 22, INK, true);
        statement.setPadding(dp(20), dp(20), dp(20), dp(20));
        statement.setBackground(background(Color.WHITE, 18));
        add(content, statement, ViewGroup.LayoutParams.WRAP_CONTENT, 16);

        int current = position;
        for (int option = 0; option < OPTIONS.length; option++) {
            int answer = 2 - option;
            boolean selected = answers[position] == answer;
            button(content, selected ? OPTIONS[option] + " · 已选" : OPTIONS[option],
                    selected, () -> choose(current, answer));
        }
        Button previous = button(content, "上一题", false, () -> {
            position--;
            render();
        });
        previous.setEnabled(position > 0);
    }

    private void choose(int questionPosition, int answer) {
        if (screen != Screen.QUIZ || position != questionPosition) return;
        answers[position] = answer;
        if (position + 1 < questions.length) {
            position++;
            render();
            return;
        }
        scores = Compass.score(questions, answers);
        compass.save(scores);
        open(Screen.RESULT);
    }

    private void showResult() {
        heading("测试结果");
        for (int axis = 0; axis < Compass.AXIS_COUNT; axis++) {
            int value = (int) Math.round(scores[axis]);
            String endpoints = compass.high[axis] + " " + value + "%    "
                    + compass.low[axis] + " " + (100 - value) + "%";
            add(content, text(endpoints, 17, INK, true), ViewGroup.LayoutParams.WRAP_CONTENT, 16);
            bar(content, value, 100, GREEN, GOLD);
        }

        Compass.Result match = compass.match(scores, answers);
        add(content, text(match.title(), 20, INK, true), ViewGroup.LayoutParams.WRAP_CONTENT, 24);
        for (Compass.Candidate candidate : match.candidates()) {
            String label = String.format(Locale.ROOT, "%s  ·  相似度 %.1f%%",
                    candidate.label(), 100.0 - candidate.distance());
            add(content, text(label, 18, GREEN, true), ViewGroup.LayoutParams.WRAP_CONTENT, 6);
        }
        button(content, "查看本次在分布中的位置", true, () -> openDistribution(true));
        button(content, "返回首页", false, () -> open(Screen.HOME));
    }

    private void openDistribution(boolean resultOrigin) {
        fromResult = resultOrigin;
        distributionAxis = 0;
        open(Screen.DISTRIBUTION);
    }

    private void showDistribution() {
        heading("本机测试分布");
        Spinner axes = new Spinner(this);
        axes.setContentDescription("选择分布维度");
        String[] axisNames = new String[Compass.AXIS_COUNT];
        for (int axis = 0; axis < axisNames.length; axis++) {
            axisNames[axis] = compass.high[axis] + " — " + compass.low[axis];
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, axisNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        axes.setAdapter(adapter);
        axes.setSelection(distributionAxis);
        add(content, axes, 48, 8);

        LinearLayout chart = column();
        add(content, chart, ViewGroup.LayoutParams.WRAP_CONTENT, 0);
        drawDistribution(chart);
        axes.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int selected, long id) {
                if (selected == distributionAxis) return;
                distributionAxis = selected;
                drawDistribution(chart);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        button(content, fromResult ? "返回测试结果" : "返回首页", false,
                () -> open(fromResult ? Screen.RESULT : Screen.HOME));
    }

    private void drawDistribution(LinearLayout chart) {
        chart.removeAllViews();
        int[] counts = compass.distribution(distributionAxis);
        String high = compass.high[distributionAxis];
        String low = compass.low[distributionAxis];
        String[] labels = {"明显偏" + high, "略偏" + high, "比较均衡", "略偏" + low, "明显偏" + low};

        int total = 0;
        int largest = 0;
        int leadingBand = -1;
        for (int band = 0; band < counts.length; band++) {
            total += counts[band];
            if (counts[band] > largest) {
                largest = counts[band];
                leadingBand = band;
            } else if (counts[band] == largest) {
                leadingBand = -1;
            }
        }
        LinearLayout summary = column();
        summary.setPadding(dp(16), dp(13), dp(16), dp(13));
        summary.setBackground(background(PALE, 16));
        add(chart, summary, ViewGroup.LayoutParams.WRAP_CONTENT, 8);
        add(summary, text("本机共记录 " + total + " 次测试", 14, MUTED, false),
                ViewGroup.LayoutParams.WRAP_CONTENT, 0);
        if (total == 0) {
            add(summary, text("完成首次测试后，这里会显示观点分布。", 16, INK, false),
                    ViewGroup.LayoutParams.WRAP_CONTENT, 6);
            return;
        }
        String headline = leadingBand >= 0 ? "最常见的是「" + labels[leadingBand] + "」"
                : "有多个倾向并列最多";
        add(summary, text(headline, 20, INK, true), ViewGroup.LayoutParams.WRAP_CONTENT, 6);

        int currentBand = -1;
        if (fromResult && scores != null) {
            int score = (int) Math.round(scores[distributionAxis]);
            currentBand = Compass.tendencyBand(score);
        }

        LinearLayout bands = column();
        bands.setPadding(dp(6), dp(5), dp(6), dp(5));
        bands.setBackground(background(Color.WHITE, 16));
        add(chart, bands, ViewGroup.LayoutParams.WRAP_CONTENT, 12);
        for (int band = 0; band < counts.length; band++) {
            boolean current = band == currentBand;
            LinearLayout row = column();
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            if (current) row.setBackground(background(PALE, 10));
            add(bands, row, ViewGroup.LayoutParams.WRAP_CONTENT, 0);

            LinearLayout line = new LinearLayout(this);
            line.setBaselineAligned(false);
            TextView label = text(labels[band] + (current ? " · 本次" : ""),
                    16, current ? GREEN : INK, current);
            line.addView(label, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView count = text(counts[band] + " 次", 15, MUTED, false);
            count.setPadding(dp(8), 0, 0, 0);
            line.addView(count);
            add(row, line, ViewGroup.LayoutParams.WRAP_CONTENT, 0);

            int color = band < 2 ? GREEN : band == 2 ? NEUTRAL : GOLD;
            bar(row, counts[band], total, color, TRACK);
        }
    }

    private void startPage() {
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(BG);
        ViewCompat.setOnApplyWindowInsetsListener(page, (view, insets) -> {
            Insets system = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(system.left, system.top, system.right, system.bottom);
            return insets;
        });
        content = column();
        content.setPadding(dp(24), dp(24), dp(24), dp(28));
        page.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(page);
        page.requestApplyInsets();
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void heading(String title) {
        add(content, text(title, 30, INK, true), ViewGroup.LayoutParams.WRAP_CONTENT, 0);
    }

    private void paragraph(String value) {
        add(content, text(value, 17, MUTED, false), ViewGroup.LayoutParams.WRAP_CONTENT, 14);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(LinearLayout parent, String label, boolean primary, Runnable action) {
        Button view = new Button(this);
        view.setText(label);
        view.setAllCaps(false);
        view.setTextSize(17);
        view.setTextColor(primary ? Color.WHITE : GREEN);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3314695B),
                background(primary ? GREEN : PALE, 14), null));
        view.setPadding(dp(16), dp(10), dp(16), dp(10));
        view.setMinimumHeight(dp(50));
        view.setOnClickListener(ignored -> action.run());
        add(parent, view, ViewGroup.LayoutParams.WRAP_CONTENT, 10);
        return view;
    }

    private void bar(LinearLayout parent, int filled, int total, int fillColor, int remainderColor) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(background(remainderColor, 6));
        track.setClipToOutline(true);
        View fill = new View(this);
        fill.setBackgroundColor(fillColor);
        if (filled > 0) {
            track.addView(fill, new LinearLayout.LayoutParams(0, -1, filled));
        }
        if (filled < total) {
            track.addView(new View(this), new LinearLayout.LayoutParams(0, -1, total - filled));
        }
        add(parent, track, 9, 5);
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void add(LinearLayout parent, View child, int height, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height < 0 ? height : dp(height));
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
