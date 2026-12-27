package app.hereisswapnil.dot.feature.navigation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static app.hereisswapnil.dot.feature.navigation.RunGuidance.Maneuver;

final class RunCueParser {
    private static final Pattern DISTANCE = Pattern.compile(
            "^(\\d+(?:[.,]\\d+)?[ \u00a0\u202f]*(?:km|m|mi|ft|yd|feet|metres?|meters?|miles?))(?=$|[ \u00a0\u202f·,])",
            Pattern.CASE_INSENSITIVE);

    private RunCueParser() {}

    static RunGuidance.Cue parse(String title, String text, String expanded, String detail) {
        String body = text.isEmpty() ? expanded : text;
        Matcher prefix = DISTANCE.matcher(title);
        String distance = "";
        String instruction = title;
        if (prefix.find()) {
            distance = prefix.group(1);
            instruction = title.substring(prefix.end()).replaceFirst("^[ \u00a0\u202f·,–-]+", "");
        }
        if (instruction.isEmpty()) {
            instruction = body;
        } else if (!body.isEmpty() && !body.equals(instruction)
                && !instruction.contains(body) && !body.contains(instruction)) {
            instruction += "\n" + body;
        } else if (body.contains(instruction)) {
            instruction = body;
        }
        if (instruction.isEmpty() && distance.isEmpty()) return null;
        if (instruction.isEmpty()) instruction = "Follow Google Maps";
        return new RunGuidance.Cue(distance, instruction, detail, maneuver(instruction));
    }

    private static Maneuver maneuver(String instruction) {
        String line = instruction.toLowerCase(Locale.ROOT);
        if (line.startsWith("turn left") || line.startsWith("take a left")) return Maneuver.LEFT;
        if (line.startsWith("turn right") || line.startsWith("take a right")) return Maneuver.RIGHT;
        if (line.startsWith("slight left") || line.startsWith("keep left")
                || line.startsWith("bear left")) return Maneuver.SLIGHT_LEFT;
        if (line.startsWith("slight right") || line.startsWith("keep right")
                || line.startsWith("bear right")) return Maneuver.SLIGHT_RIGHT;
        if (line.startsWith("make a u-turn") || line.startsWith("u-turn")) return Maneuver.U_TURN;
        if (line.startsWith("head ") || line.startsWith("continue straight")
                || line.startsWith("go straight")) return Maneuver.STRAIGHT;
        return Maneuver.GUIDANCE;
    }
}
