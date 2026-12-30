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

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

/** Tests for NeedlemanWunschEditDistance */
@RunWith(JUnit4.class)
public class NeedlemanWunschEditDistanceTest {

  @Test
  public void longGapCostsTheSameInEitherDirection() {
    String longer = "a".repeat(1_000_000);
    // One gap opening and one continuation charge per deleted or inserted character.
    assertThat(NeedlemanWunschEditDistance.getEditDistance(longer, "a", true, 1, 1, 1))
        .isEqualTo(longer.length());
    assertThat(NeedlemanWunschEditDistance.getEditDistance("a", longer, true, 1, 1, 1))
        .isEqualTo(longer.length());
  }

  @Test
  public void expensiveGapsDoNotBeatAnExactMatch() {
    assertThat(NeedlemanWunschEditDistance.getEditDistance("a", "a", true, 1, Integer.MAX_VALUE, 0))
        .isEqualTo(0);
    assertThat(NeedlemanWunschEditDistance.getWorstCaseEditDistance(1, 1, 1, Integer.MAX_VALUE, 0))
        .isEqualTo(1);
  }

  @Test
  public void expensiveSubstitutionDoesNotBeatTwoGaps() {
    assertThat(NeedlemanWunschEditDistance.getWorstCaseEditDistance(1, 2, Integer.MAX_VALUE, 1, 1))
        .isEqualTo(5);
    assertThat(
            NeedlemanWunschEditDistance.getNormalizedEditDistance(
                "a", "aa", true, Integer.MAX_VALUE, 1, 1))
        .isEqualTo(0.4);
  }

  @Test
  public void normalizedDistanceUsesBothUncappedCosts() {
    // Two substitutions cost 2.4 billion, out of a possible 3.6 billion.
    assertThat(
            NeedlemanWunschEditDistance.getNormalizedEditDistance(
                "aaa", "abb", true, 1_200_000_000, Integer.MAX_VALUE, 1))
        .isEqualTo(2.0 / 3);
  }

  @Test
  public void publicIntegerCostsSaturateAtTheBoundary() {
    assertThat(NeedlemanWunschEditDistance.getEditDistance("", "a", true, 1, Integer.MAX_VALUE, 1))
        .isEqualTo(Integer.MAX_VALUE);
    assertThat(
            NeedlemanWunschEditDistance.getWorstCaseEditDistance(
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                Integer.MAX_VALUE))
        .isEqualTo(Integer.MAX_VALUE);
  }

  @Test
  public void oppositeGapsCanReplaceAnExpensiveSubstitution() {
    // Delete b and insert d for two gap openings and two characters.
    assertThat(NeedlemanWunschEditDistance.getEditDistance("abc", "adc", true, 9, 1, 1))
        .isEqualTo(4);
    assertThat(NeedlemanWunschEditDistance.getNormalizedEditDistance("abc", "adc", true, 9, 1, 1))
        .isEqualTo(0.5);
  }

  @Test
  public void oppositeGapsChargeEachOpeningOnce() {
    assertThat(NeedlemanWunschEditDistance.getEditDistance("abbc", "addc", true, 9, 1, 1))
        .isEqualTo(6);
  }

  @Test
  public void normalizesFreeEditsToZero() {
    assertThat(NeedlemanWunschEditDistance.getNormalizedEditDistance("a", "b", true, 0, 1, 1))
        .isEqualTo(0.0);
    assertThat(NeedlemanWunschEditDistance.getNormalizedEditDistance("", "a", true, 1, 0, 0))
        .isEqualTo(0.0);
  }

  @Test
  public void needlemanWunschEditDistance_returnsZero_withIdenticalNames() {
    String identifier = "foo";

    double distance =
        NeedlemanWunschEditDistance.getEditDistance(
            identifier, identifier, /* caseSensitive= */ false, 1, 1, 10);

    assertThat(distance).isEqualTo(0.0);
  }

  @Test
  public void needlemanWunschEditDistance_matchesLevenschtein_withHugeGapCost() {
    String identifier = "fooBar";
    String otherIdentifier = "bazQux";

    double levenschtein = LevenshteinEditDistance.getEditDistance(identifier, otherIdentifier);
    double needlemanWunsch =
        NeedlemanWunschEditDistance.getEditDistance(
            identifier, otherIdentifier, /* caseSensitive= */ false, 1, 1000, 1000);

    assertThat(needlemanWunsch).isEqualTo(levenschtein);
  }

  @Test
  public void needlemanWunschEditDistanceWorstCase_matchesLevenschtein_withHugeGapCost() {
    String identifier = "fooBar";
    String otherIdentifier = "bazQux";

    double levenschtein =
        LevenshteinEditDistance.getWorstCaseEditDistance(
            identifier.length(), otherIdentifier.length());
    double needlemanWunsch =
        NeedlemanWunschEditDistance.getWorstCaseEditDistance(
            identifier.length(), otherIdentifier.length(), 1, 1000, 1000);

    assertThat(needlemanWunsch).isEqualTo(levenschtein);
  }
}
