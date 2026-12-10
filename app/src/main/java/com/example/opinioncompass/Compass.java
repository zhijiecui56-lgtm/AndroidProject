package com.example.opinioncompass;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class Compass {
    static final int AXIS_COUNT = 5;
    static final int QUESTION_COUNT = 20;

    // Each row has four statements supporting the high endpoint, then four supporting the low endpoint.
    private static final String[][] BANK = {
        {
            "电力供应关系民生，应由公共机构统一规划产能。",
            "对于部分生活必需品，政府应设定价格上限。",
            "保障性住房应由政府制定供给目标并组织建设。",
            "基础通信网络应主要由公共部门投资和运营。",
            "普通商品的价格应主要由市场供求决定。",
            "公共交通线路可以通过公开竞争交给不同企业运营。",
            "面对供应短缺，允许价格变动比统一限价更合适。",
            "新兴行业的投资方向更适合由各家企业自行判断。"
        },
        {
            "遇到跨境危机，各国应接受共同机构协调防范措施。",
            "在国际救灾中，应优先按灾情分配援助资源。",
            "即使本国短期成本增加，也应履行多边协议承诺。",
            "各国应共同制定跨境河流和海域的保护规则。",
            "重要产业的标准应优先考虑本国需求。",
            "在供应紧张时，本国必需品产能应优先满足国内。",
            "国际合作若限制本国政策调整，应保留退出选项。",
            "公共采购应优先使用国内供应商。"
        },
        {
            "公共机构调取个人通信记录前，应取得独立司法审查。",
            "成年人应能自行决定生活方式，只要没有具体损害他人。",
            "和平集会采取事前告知制更合适。",
            "公众应能查阅政府收集了哪些与自己有关的信息。",
            "发生公共安全危机时，临时扩大政府监控范围是合理的。",
            "为维持公共场所秩序，执法机构应有更大的现场裁量权。",
            "大型公共集会应事先得到主管部门批准。",
            "紧急情况下，公共部门可以先限制通行，再补办审查程序。"
        },
        {
            "当传统规矩限制平等参与时，应尽快修订相关规矩。",
            "现有制度出现持续性问题时，可以先试行新的做法。",
            "学校和社区应逐步调整传统礼仪中的性别分工。",
            "公共机构应定期重新审视沿袭已久的办事流程。",
            "公共制度改革应先考虑延续已经行之有年的做法。",
            "即使年轻一代的观念改变，公共仪式也应尽量保留传统形式。",
            "在新做法的长期影响尚不清楚时，应继续沿用现行规则。",
            "社区的节庆安排应以传承本地习俗为先。"
        },
        {
            "即便减少部分新增岗位，也应保留重要湿地。",
            "即便短期出行成本上升，城市也应优先降低交通排放。",
            "能源项目即使有利于供电，也应为重要野生动物栖息地让步。",
            "工业扩张应等到当地排污治理能力达标后再推进。",
            "就业机会紧缺时，可以适当放宽新工厂的环保准入要求。",
            "如果能明显缓解交通拥堵，可以在普通绿地上扩建道路。",
            "当能源价格持续上涨时，应优先扩大现有能源供给。",
            "对正在发展中的产业，可以延后一段时间执行新的减排要求。"
        }
    };

    final String[] high = new String[AXIS_COUNT];
    final String[] low = new String[AXIS_COUNT];
    private final List<Profile> profiles = new ArrayList<>();
    private final SharedPreferences preferences;
    private final int minNonNeutral;
    private final double centerLimit;
    private final double bestLimit;
    private final double nearGap;

    Compass(Context context) throws IOException, JSONException {
        JSONObject model;
        try (InputStreamReader input = new InputStreamReader(
                context.getAssets().open("ideology-reference.zh-CN.json"), StandardCharsets.UTF_8)) {
            StringBuilder json = new StringBuilder();
            char[] buffer = new char[4096];
            int length;
            while ((length = input.read(buffer)) != -1) {
                json.append(buffer, 0, length);
            }
            model = new JSONObject(json.toString());
        }
        JSONArray axes = model.getJSONArray("axes");
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            JSONObject item = axes.getJSONObject(axis);
            high[axis] = item.getString("high");
            low[axis] = item.getString("low");
        }
        JSONObject thresholds = model.getJSONObject("thresholds");
        minNonNeutral = thresholds.getInt("minNonNeutralAnswers");
        centerLimit = thresholds.getDouble("maxCenterDistanceForNoLabel");
        bestLimit = thresholds.getDouble("maxBestDistance");
        nearGap = thresholds.getDouble("nearGap");
        JSONArray labels = model.getJSONArray("labels");
        for (int index = 0; index < labels.length(); index++) {
            JSONObject label = labels.getJSONObject(index);
            double[] coordinates = new double[AXIS_COUNT];
            for (int axis = 0; axis < AXIS_COUNT; axis++) {
                coordinates[axis] = label.getJSONArray("coordinates").getDouble(axis);
            }
            profiles.add(new Profile(label.getString("id"), label.getString("label"), coordinates));
        }
        preferences = context.getSharedPreferences("compass_" + model.getString("modelVersion"),
                Context.MODE_PRIVATE);
    }

    int profileCount() {
        return profiles.size();
    }

    static int[] drawQuestions() {
        List<Integer> selected = new ArrayList<>();
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            for (int half = 0; half < 2; half++) {
                List<Integer> pool = new ArrayList<>();
                for (int offset = 0; offset < 4; offset++) {
                    pool.add(axis * 8 + half * 4 + offset);
                }
                Collections.shuffle(pool);
                selected.addAll(pool.subList(0, 2));
            }
        }
        Collections.shuffle(selected);
        int[] questions = new int[QUESTION_COUNT];
        for (int index = 0; index < questions.length; index++) {
            questions[index] = selected.get(index);
        }
        return questions;
    }

    static String statement(int id) {
        return BANK[id / 8][id % 8];
    }

    static double[] score(int[] questions, int[] answers) {
        int[] totals = new int[AXIS_COUNT];
        for (int index = 0; index < questions.length; index++) {
            int id = questions[index];
            int direction = id % 8 < 4 ? 1 : -1;
            totals[id / 8] += answers[index] * direction;
        }
        double[] scores = new double[AXIS_COUNT];
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            scores[axis] = (totals[axis] + 8) * 100.0 / 16;
        }
        return scores;
    }

    Result match(double[] scores, int[] answers) {
        int nonNeutral = 0;
        for (int answer : answers) {
            if (answer != 0) nonNeutral++;
        }
        if (nonNeutral < minNonNeutral) {
            return new Result("有效倾向作答较少，暂无参考标签", Collections.emptyList());
        }
        if (distance(scores, new double[]{50, 50, 50, 50, 50}) <= centerLimit) {
            return new Result("本次结果整体接近中点", Collections.emptyList());
        }
        List<Candidate> sorted = new ArrayList<>();
        for (Profile profile : profiles) {
            sorted.add(new Candidate(profile.id, profile.label, distance(scores, profile.coordinates)));
        }
        sorted.sort(Comparator.comparingDouble(Candidate::distance).thenComparing(Candidate::id));
        double best = sorted.get(0).distance;
        if (best > bestLimit) {
            return new Result("与现有参考标签距离较远", Collections.emptyList());
        }
        List<Candidate> near = new ArrayList<>();
        for (Candidate candidate : sorted) {
            if (candidate.distance - best >= nearGap) break;
            near.add(candidate);
        }
        String title = near.size() == 1 ? "最接近的参考标签"
                : near.size() == 2 ? "两个接近的参考标签" : "多个参考标签接近";
        return new Result(title, near);
    }

    private static double distance(double[] scores, double[] coordinates) {
        double squared = 0;
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            double delta = scores[axis] - coordinates[axis];
            squared += delta * delta;
        }
        return Math.sqrt(squared / AXIS_COUNT);
    }

    private JSONArray records() {
        try {
            return new JSONArray(preferences.getString("records", "[]"));
        } catch (JSONException error) {
            return new JSONArray();
        }
    }

    void save(double[] scores) {
        JSONArray history = records();
        JSONArray record = new JSONArray();
        for (double score : scores) record.put((int) Math.round(score));
        history.put(record);
        preferences.edit().putString("records", history.toString()).apply();
    }

    int[] distribution(int axis) {
        int[] counts = new int[5];
        JSONArray history = records();
        for (int index = 0; index < history.length(); index++) {
            JSONArray record = history.optJSONArray(index);
            if (record == null) continue;
            int score = record.optInt(axis, -1);
            if (score >= 0 && score <= 100) counts[tendencyBand(score)]++;
        }
        return counts;
    }

    static int tendencyBand(int score) {
        if (score >= 70) return 0;
        if (score >= 56) return 1;
        if (score >= 45) return 2;
        if (score >= 31) return 3;
        return 4;
    }

    private record Profile(String id, String label, double[] coordinates) {}

    record Candidate(String id, String label, double distance) {}

    record Result(String title, List<Candidate> candidates) {}
}
