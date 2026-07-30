import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Solution {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        List<String> lines = new ArrayList<>();

        while (scanner.hasNextLine()) {
            lines.add(scanner.nextLine());
        }
        scanner.close();

        System.out.println(buildLineIndex(lines));
        System.out.println(buildBlankClassification(lines));
        System.out.println(buildWordCounts(lines));
        System.out.println(buildCharacterCounts(lines));
        System.out.println(buildLongestLineTracker(lines));
    }

    private static String buildLineIndex(List<String> lines) {
        List<String> results = new ArrayList<>();
        int count = 0;
        for (String line : lines) {
            count++;
            results.add("{\"line\":[\"" + count + "\"]}");
        }
        return toJsonArray(results);
    }

    private static String buildBlankClassification(List<String> lines) {
        List<String> results = new ArrayList<>();
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                results.add("{\"type\":[\"blank\"]}");
            } else {
                results.add("{\"type\":[\"content\"]}");
            }
        }
        return toJsonArray(results);
    }

    private static String buildWordCounts(List<String> lines) {
        List<String> results = new ArrayList<>();
        for (String line : lines) {
            int count = line.trim().isEmpty() ? 0 : line.trim().split("\\s+").length;
            results.add("{\"words\":[\"" + count + "\"]}");
        }
        return toJsonArray(results);
    }

    private static String buildCharacterCounts(List<String> lines) {
        List<String> results = new ArrayList<>();
        for (String line : lines) {
            results.add("{\"chars\":[\"" + line.length() + "\"]}");
        }
        return toJsonArray(results);
    }

    private static String buildLongestLineTracker(List<String> lines) {
        List<String> results = new ArrayList<>();
        int maxSoFar = 0;
        for (String line : lines) {
            maxSoFar = Math.max(maxSoFar, line.length());
            results.add("{\"max\":[\"" + maxSoFar + "\"]}");
        }
        return toJsonArray(results);
    }

    private static String toJsonArray(List<String> values) {
        StringBuilder builder = new StringBuilder();
        builder.append("[");
        for (int i = 0; i < values.size(); i++) {
            builder.append(values.get(i));
            if (i < values.size() - 1) {
                builder.append(",");
            }
        }
        builder.append("]");
        return builder.toString();
    }
}
