/*
 * Copyright 2017 The Error Prone Authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.errorprone.names;

import com.google.common.base.Ascii;
import com.google.common.primitives.Ints;

/**
 * The Needleman-Wunsch algorithm for finding least-cost string edit distances between pairs of
 * strings. Like Levenshtein, but this version allows for a sequence of adjacent
 * deletions/insertions to cost less than the total cost of each individual deletion/insertion, so
 * that, for example editing {@code Christopher} into {@code Chris} (dropping 6 characters) is not 6
 * times as expensive as editing {@code Christopher} into {@code Christophe}.
 *
 * <p>See https://en.wikipedia.org/wiki/Needleman-Wunsch_algorithm
 *
 * @author alanw@google.com (Alan Wendt)
 */
public final class NeedlemanWunschEditDistance {

  private NeedlemanWunschEditDistance() {
    /* disallow instantiation */
  }

  /**
   * Returns the edit distance between two strings. Levenshtein charges the same cost for each
   * insertion or deletion. This algorithm is slightly more general in that it charges a sequence of
   * adjacent insertions/deletions an up-front cost plus an incremental cost per insert/delete
   * operation. The idea is that Christopher -&gt; Chris should be less than 6 times as expensive as
   * Christopher -&gt; Christophe. The calculation takes time proportional to the product of the
   * input lengths. The rolling rows use space proportional to the shorter length. Ignoring case can
   * also require copies of both inputs.
   *
   * @param source source string.
   * @param target target string
   * @param caseSensitive if true, case is used in comparisons and 'a' != 'A'.
   * @param changeCost cost of changing one character
   * @param openGapCost cost to open a gap to insert or delete some characters.
   * @param continueGapCost marginal cost to insert or delete next character.
   * @return the minimum edit cost, capped at {@link Integer#MAX_VALUE} for nonnegative costs
   */
  public static int getEditDistance(
      String source,
      String target,
      boolean caseSensitive,
      int changeCost,
      int openGapCost,
      int continueGapCost) {

    return Ints.saturatedCast(
        distance(source, target, caseSensitive, changeCost, openGapCost, continueGapCost));
  }

  /** Retain full costs until the winning script is known, including for normalization. */
  private static long distance(
      String source,
      String target,
      boolean caseSensitive,
      int changeCost,
      long openGapCost,
      long continueGapCost) {
    if (!caseSensitive) {
      source = Ascii.toLowerCase(source);
      target = Ascii.toLowerCase(target);
    }

    // Insertion and deletion costs are identical. Use the shorter input for the columns.
    if (source.length() < target.length()) {
      String swap = source;
      source = target;
      target = swap;
    }

    int sourceLength = source.length();
    int targetLength = target.length();

    if (sourceLength == 0) {
      return scriptCost(openGapCost, continueGapCost, targetLength);
    }

    if (targetLength == 0) {
      return scriptCost(openGapCost, continueGapCost, sourceLength);
    }

    // A nonnegative optimum is bounded by deleting and reinserting both strings.
    // Even at maximum int lengths and costs, two such gaps fit in a long.
    // Keep the previous and current rows for each possible final operation.
    long[][] match = new long[2][targetLength + 1];
    long[][] delete = new long[2][targetLength + 1];
    long[][] insert = new long[2][targetLength + 1];
    long firstGapUnit = openGapCost + continueGapCost;

    // Impossible boundary states can be extended by at most one continuation
    // before comparison with a reachable path. Leave room for that addition.
    long unreachable = Long.MAX_VALUE - Integer.MAX_VALUE;
    for (int j = 1; j <= targetLength; j++) {
      match[0][j] = insert[0][j] = scriptCost(openGapCost, continueGapCost, j);
      delete[0][j] = unreachable;
    }

    for (int i = 1; i <= sourceLength; i++) {
      int row = i & 1;
      int previous = 1 - row;
      match[row][0] = delete[row][0] = scriptCost(openGapCost, continueGapCost, i);
      insert[row][0] = unreachable;
      char sourceI = source.charAt(i - 1);
      for (int j = 1; j <= targetLength; j++) {
        int cost = sourceI == target.charAt(j - 1) ? 0 : changeCost;
        match[row][j] =
            cost
                + minimum(match[previous][j - 1], insert[previous][j - 1], delete[previous][j - 1]);

        // Opening a gap may follow a match or a gap in the opposite direction.
        delete[row][j] =
            Math.min(
                Math.min(match[previous][j], insert[previous][j]) + firstGapUnit,
                delete[previous][j] + continueGapCost);
        insert[row][j] =
            Math.min(
                Math.min(match[row][j - 1], delete[row][j - 1]) + firstGapUnit,
                insert[row][j - 1] + continueGapCost);
      }
    }

    int last = sourceLength & 1;
    return minimum(
        match[last][targetLength], insert[last][targetLength], delete[last][targetLength]);
  }

  private static long minimum(long match, long insert, long delete) {
    return Math.min(match, Math.min(insert, delete));
  }

  /**
   * Returns the worst-case edit cost, capped at {@link Integer#MAX_VALUE} for nonnegative costs.
   */
  public static int getWorstCaseEditDistance(
      int sourceLength, int targetLength, int changeCost, int openGapCost, int continueGapCost) {

    return Ints.saturatedCast(
        worstCase(sourceLength, targetLength, changeCost, openGapCost, continueGapCost));
  }

  private static long worstCase(
      int sourceLength, int targetLength, long changeCost, long openGapCost, long continueGapCost) {
    int maxLen = Math.max(sourceLength, targetLength);
    int minLen = Math.min(sourceLength, targetLength);

    // Compute maximum cost of changing one string into another.  If the
    // lengths differ, you'll need maxLen - minLen insertions or deletions.
    long totChangeCost =
        scriptCost(openGapCost, continueGapCost, maxLen - minLen) + minLen * changeCost;

    // Another possibility is to just delete the entire source and insert the
    // target, and not do any changes.
    long blowAwayCost =
        scriptCost(openGapCost, continueGapCost, sourceLength)
            + scriptCost(openGapCost, continueGapCost, targetLength);

    return Math.min(totChangeCost, blowAwayCost);
  }

  /**
   * Returns a normalized edit distance between 0 and 1. This is useful if you are comparing or
   * aggregating distances of different pairs of strings. A zero-cost edit has normalized distance
   * zero, even if the worst-case cost is zero. The ratio uses the uncapped costs.
   */
  public static double getNormalizedEditDistance(
      String source,
      String target,
      boolean caseSensitive,
      int changeCost,
      int openGapCost,
      int continueGapCost) {

    long distance =
        distance(source, target, caseSensitive, changeCost, openGapCost, continueGapCost);
    if (distance == 0) {
      return 0.0;
    }
    return (double) distance
        / worstCase(source.length(), target.length(), changeCost, openGapCost, continueGapCost);
  }

  /**
   * Return the cost of a script consisting of a contiguous sequence of insertions or a contiguous
   * sequence of deletions.
   */
  private static long scriptCost(long openGapCost, long continueGapCost, int scriptLength) {
    return (scriptLength == 0) ? 0 : openGapCost + scriptLength * continueGapCost;
  }
}
