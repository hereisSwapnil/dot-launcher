package app.hereisswapnil.dot.feature.drawer.domain.usecase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

import app.hereisswapnil.dot.core.model.InstalledApp;

/**
 * Filters and ranks an app list by query (supporting exact, prefix, word-prefix,
 * substring, subsequence, and typo-tolerant Damerau-Levenshtein fuzzy matching),
 * excluding hidden apps. Pure logic – no Android framework dependency.
 */
public class SearchAppsUseCase {

    private static final int NO_MATCH = -1;

    private static final class ScoredApp {
        final InstalledApp app;
        final int score;

        ScoredApp(InstalledApp app, int score) {
            this.app   = app;
            this.score = score;
        }
    }

    public List<InstalledApp> execute(List<InstalledApp> all, String query, Set<String> hiddenKeys) {
        return execute(all, query, hiddenKeys, app -> app.label);
    }

    public List<InstalledApp> execute(List<InstalledApp> all,
                                      String query,
                                      Set<String> hiddenKeys,
                                      Function<InstalledApp, String> labelProvider) {
        List<InstalledApp> results = new ArrayList<>();
        if (all == null) return results;

        String q = (query == null) ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            for (InstalledApp app : all) {
                if (hiddenKeys != null && hiddenKeys.contains(app.key)) continue;
                results.add(app);
            }
            return results;
        }

        String compactQ = compact(q);
        List<ScoredApp> scored = new ArrayList<>();
        for (InstalledApp app : all) {
            if (hiddenKeys != null && hiddenKeys.contains(app.key)) continue;
            String rawLabel = labelProvider != null ? labelProvider.apply(app) : app.label;
            int score = scoreLabels(q, compactQ, rawLabel, app.label);
            if (score != NO_MATCH) {
                scored.add(new ScoredApp(app, score));
            }
        }

        scored.sort((a, b) -> Integer.compare(a.score, b.score));
        for (ScoredApp s : scored) {
            results.add(s.app);
        }
        return results;
    }

    /** Keep one result per app, preferring the visible name when both scores tie. */
    static int scoreLabels(String q, String compactQ, String visible, String original) {
        int score = visible == null ? NO_MATCH
                : scoreMatch(q, compactQ, visible.trim().toLowerCase(Locale.ROOT));
        if (score == 0 || original == null || original.equals(visible)) return score;

        int alias = scoreMatch(q, compactQ, original.trim().toLowerCase(Locale.ROOT));
        if (alias == NO_MATCH) return score;
        // Reserve zero for exact visible matches, even when a renamed app sorts first.
        return score == NO_MATCH ? alias + 1 : Math.min(score, alias + 1);
    }

    /**
     * Returns a non-negative match score (lower is better), or {@link #NO_MATCH}.
     */
    static int scoreMatch(String q, String compactQ, String label) {
        if (label.isEmpty()) return NO_MATCH;

        // Tier 0: Exact or full-label prefix match
        if (label.equals(q)) return 0;
        if (label.startsWith(q)) return 10 + Math.min(80, label.length() - q.length());

        String compactLabel = compact(label);
        if (!compactQ.isEmpty()) {
            if (compactLabel.equals(compactQ)) return 5;
            if (compactLabel.startsWith(compactQ)) {
                return 20 + Math.min(80, compactLabel.length() - compactQ.length());
            }
        }

        // Tier 1: Word-start prefix match (e.g. "maps" -> "Google Maps")
        String[] words = splitWords(label);
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.startsWith(q)) {
                return 100 + i * 10 + Math.min(80, w.length() - q.length());
            }
        }

        // Tier 2: Substring match
        int subIdx = label.indexOf(q);
        if (subIdx >= 0) {
            return 300 + Math.min(100, subIdx * 4) + Math.min(80, label.length() - q.length());
        }
        if (!compactQ.isEmpty()) {
            int compactSubIdx = compactLabel.indexOf(compactQ);
            if (compactSubIdx >= 0) {
                return 350 + Math.min(100, compactSubIdx * 4)
                        + Math.min(80, compactLabel.length() - compactQ.length());
            }
        }

        // Tier 3: Ordered subsequence / acronym match (e.g. "whtsp" -> "WhatsApp", "gm" -> "Google Maps")
        String subTarget = !compactQ.isEmpty() ? compactQ : q;
        if (subTarget.length() >= 2) {
            int subseqPenalty = subsequencePenalty(subTarget, compactLabel);
            if (subseqPenalty != NO_MATCH) {
                return 500 + Math.min(180, subseqPenalty);
            }
        }

        // Tier 4: Typo-tolerant Damerau-Levenshtein match (substitutions, transpositions, insertions, deletions)
        String fuzzyQ = !compactQ.isEmpty() ? compactQ : q;
        int maxEdits = maxAllowedEdits(fuzzyQ.length());
        if (maxEdits == 0) return NO_MATCH;

        int bestFuzzy = NO_MATCH;
        int labelDistScore = bestPrefixEditScore(fuzzyQ, compactLabel, maxEdits, 0);
        if (labelDistScore != NO_MATCH) {
            bestFuzzy = labelDistScore;
        }

        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.isEmpty()) continue;
            int wordScore = bestPrefixEditScore(fuzzyQ, w, maxEdits, i * 15);
            if (wordScore != NO_MATCH && (bestFuzzy == NO_MATCH || wordScore < bestFuzzy)) {
                bestFuzzy = wordScore;
            }
        }

        return bestFuzzy != NO_MATCH ? 700 + bestFuzzy : NO_MATCH;
    }

    private static int maxAllowedEdits(int queryLen) {
        if (queryLen < 3) return 0;
        if (queryLen <= 5) return 1;
        if (queryLen <= 9) return 2;
        return 3;
    }

    /**
     * Computes restricted Damerau-Levenshtein distance between {@code query} and prefixes of
     * {@code target}, returning a penalty score or {@link #NO_MATCH} if all exceed {@code maxEdits}.
     */
    private static int bestPrefixEditScore(String query, String target, int maxEdits, int basePenalty) {
        int n = query.length();
        int m = target.length();
        if (m == 0 || n - maxEdits > m) return NO_MATCH;

        int[][] dp = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) dp[i][0] = i;
        for (int j = 0; j <= m; j++) dp[0][j] = j;

        for (int i = 1; i <= n; i++) {
            char qc = query.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                char tc = target.charAt(j - 1);
                int cost = (qc == tc) ? 0 : 1;
                int best = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );
                if (i > 1 && j > 1
                        && qc == target.charAt(j - 2)
                        && query.charAt(i - 2) == tc) {
                    best = Math.min(best, dp[i - 2][j - 2] + 1);
                }
                dp[i][j] = best;
            }
        }

        int minJ = Math.max(1, n - maxEdits);
        int maxJ = Math.min(m, n + maxEdits);
        int bestScore = NO_MATCH;

        for (int j = minJ; j <= maxJ; j++) {
            int dist = dp[n][j];
            if (dist <= maxEdits) {
                int trailing = m - j;
                int score = basePenalty + dist * 100 + Math.min(50, trailing * 2);
                if (bestScore == NO_MATCH || score < bestScore) {
                    bestScore = score;
                }
            }
        }
        return bestScore;
    }

    private static int subsequencePenalty(String query, String target) {
        int qi = 0;
        int qLen = query.length();
        int tLen = target.length();
        if (qLen > tLen) return NO_MATCH;

        int firstIdx = -1;
        int lastIdx = -1;
        int gaps = 0;

        for (int ti = 0; ti < tLen && qi < qLen; ti++) {
            if (target.charAt(ti) == query.charAt(qi)) {
                if (firstIdx == -1) firstIdx = ti;
                if (lastIdx != -1) gaps += (ti - lastIdx - 1);
                lastIdx = ti;
                qi++;
            }
        }
        if (qi < qLen) return NO_MATCH;
        return firstIdx * 2 + gaps * 3 + Math.min(40, tLen - qLen);
    }

    private static String compact(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) sb.append(c);
        }
        return sb.toString();
    }

    private static String[] splitWords(String s) {
        return s.split("[^\\p{Alnum}]+");
    }
}
