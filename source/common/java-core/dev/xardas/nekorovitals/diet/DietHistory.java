package dev.xardas.nekorovitals.diet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * A player's last meals, newest first, as item ids; "" is an empty meal (added on death). Pure arithmetic, used by the
 * server and, with the numbers the server sends, by the client for tooltips.
 */
public final class DietHistory {
    /**
     * The numbers from the config that the arithmetic needs: values = food id to its value (number of different
     * ingredients; foods not in it are worth 1), target = average meal value for a score of 100, favorite = the
     * player's favorite food ("" = none), which never loses value and is worth favoriteValue.
     */
    public record Rules(int meals, double repeatLoss, int fullNutritionTimes, double nutritionLoss, double minNutrition,
                        Map<String, Double> values, double target, String favorite, double favoriteValue) {
        public static Rules of(DietConfig config, Map<String, Double> values, String favorite) {
            return new Rules(config.meals, config.repeatLoss, config.fullNutritionTimes, config.nutritionLoss,
                    config.minNutrition, values, config.target, favorite == null ? "" : favorite,
                    config.target * config.favoriteScore / 100.0);
        }

        int capacity() {
            return meals;
        }

        /** The value of a food before repeats lower it. */
        public double value(String food) {
            Double v = values.get(food);
            return v == null ? 1 : v;
        }

        boolean favorite(String food) {
            return !favorite.isEmpty() && favorite.equals(food);
        }
    }

    private static final String EMPTY = "";
    private final List<String> meals = new ArrayList<>();

    public void add(String food, Rules rules) {
        meals.add(0, food);
        trim(rules);
    }

    public void addEmpty(int count, Rules rules) {
        for (int i = 0; i < count; i++) meals.add(0, EMPTY);
        trim(rules);
    }

    private void trim(Rules rules) {
        while (meals.size() > rules.capacity()) meals.remove(meals.size() - 1);
    }

    /** The remembered meals, newest first ("" = an empty meal); for the Vitals screen. */
    public List<String> meals() {
        return java.util.Collections.unmodifiableList(meals);
    }

    /** How many times the food is remembered now. */
    public int times(String food) {
        int n = 0;
        for (String m : meals) if (m.equals(food)) n++;
        return n;
    }

    public boolean isEmpty() {
        return meals.isEmpty();
    }

    /** How many times this food is among the remembered meals from index from (0 = newest) to the oldest. */
    private int count(String food, int from, Rules rules) {
        int n = 0;
        for (int j = from; j < Math.min(meals.size(), rules.meals()); j++) {
            if (meals.get(j).equals(food)) n++;
        }
        return n;
    }

    /**
     * Value of meal i (0 = newest): the food's value, times its freshness: 1 for the oldest remembered meal of its
     * food, repeat_loss less for each older meal of the same food (the 2nd time 0.9, the 3rd 0.8 ... down to 0).
     * An empty meal is worth 0; the favorite food always counts as favoriteValue.
     */
    private double value(int i, Rules rules) {
        String food = meals.get(i);
        if (food.isEmpty()) return 0;
        if (rules.favorite(food)) return rules.favoriteValue();
        return rules.value(food) * Math.max(0, 1 - rules.repeatLoss() * count(food, i + 1, rules));
    }

    /**
     * Variety score from 0 to 100: the average value of the remembered meals compared with the target (an average
     * of target gives 100); places not eaten yet count half the target, so a new player starts at 50.
     */
    public double score(Rules rules) {
        double sum = 0;
        for (int i = 0; i < rules.meals(); i++) sum += i < meals.size() ? value(i, rules) : rules.target() / 2;
        return Math.min(100, sum * 100 / (rules.meals() * rules.target()));
    }

    /** How many meals in a row, from the newest, are this food. */
    public int streak(String food) {
        int n = 0;
        for (String meal : meals) {
            if (!meal.equals(food)) break;
            n++;
        }
        return n;
    }

    /** The score change (in points of 100) is "no change" within this much. */
    private static final double SAME = 0.05;

    /** From this many points up or down a change counts as big: half of what one fresh meal of value 1 is worth. */
    private static double big(Rules rules) {
        return 50.0 / (rules.meals() * rules.target());
    }

    /**
     * Appetite for a food, 0 to 6, from what eating it now does to the variety score:
     * 0 = this meal would be worth nothing (eaten too often); 1 = big drop; 2 = small drop; 3 = no change;
     * 4 = small rise; 5 = big rise; 6 = not among the remembered meals, the best choice even when the score cannot rise.
     */
    public int appetite(String food, Rules rules) {
        int times = count(food, 0, rules);
        double change = change(food, rules);
        // a new food is dark green unless it lowers the score (a simple food in a rich diet): the frame must match
        // the tooltip line (user, 2026-12-02)
        if (times == 0 && change >= -SAME) return 6;
        if (times > 0 && !rules.favorite(food) && 1 - rules.repeatLoss() * times <= 0) return 0;
        if (change >= big(rules)) return 5;
        if (change > SAME) return 4;
        if (change >= -SAME) return 3;
        if (change > -big(rules)) return 2;
        return 1;
    }

    /** How many score points (of 100) eating this food now adds; negative when it lowers the score. */
    public double change(String food, Rules rules) {
        DietHistory after = new DietHistory();
        after.meals.addAll(meals);
        after.add(food, rules);
        return after.score(rules) - score(rules);
    }

    /**
     * What eating this food does to the variety, for the tooltip: "big_minus", "minus", "none", "plus", "big_plus",
     * or "best" for a new food (appetite 6) that cannot raise the score because it is already at the top.
     */
    public String effect(String food, Rules rules, int appetite) {
        double change = change(food, rules);
        if (change >= big(rules)) return "big_plus";
        if (change > SAME) return "plus";
        if (change >= -SAME) return appetite == 6 ? "best" : "none";
        if (change > -big(rules)) return "minus";
        return "big_minus";
    }

    /**
     * How long eating this food takes now, as a part of the normal time: best for a new food or one that raises the
     * score a lot, 1 when the score stays about the same or rises a little, and longer the more points it costs
     * (1 + perPoint for each lost point, at most max).
     */
    public double eatTime(String food, Rules rules, double best, double perPoint, double max) {
        double change = change(food, rules);
        if (count(food, 0, rules) == 0 || change >= big(rules)) return best;
        if (change >= -SAME) return 1;
        return Math.min(max, 1 + perPoint * -change);
    }

    /**
     * How much of its hunger and saturation this food would give now: fully while it would be at most the
     * full_nutrition_times-th meal of this food in memory, then nutrition_loss less for each further time, at least
     * min_nutrition.
     */
    public double nutrition(String food, Rules rules) {
        if (rules.favorite(food)) return 1;
        int times = count(food, 0, rules) + 1;
        if (times <= rules.fullNutritionTimes()) return 1;
        return Math.max(rules.minNutrition(), 1 - rules.nutritionLoss() * (times - rules.fullNutritionTimes()));
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (String food : meals) list.add(StringTag.valueOf(food));
        return list;
    }

    public void load(CompoundTag tag, String key) {
        meals.clear();
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) meals.add(list.getString(i));
    }

    public void copyFrom(DietHistory other) {
        meals.clear();
        meals.addAll(other.meals);
    }
}
