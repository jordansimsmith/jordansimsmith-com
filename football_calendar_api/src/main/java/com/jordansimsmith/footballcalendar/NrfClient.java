package com.jordansimsmith.footballcalendar;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface NrfClient {
  record NrfFixture(
      String id,
      String homeTeamName,
      String awayTeamName,
      Instant timestamp,
      @Nullable String venue,
      @Nullable String address,
      @Nullable Double latitude,
      @Nullable Double longitude,
      @Nullable String status) {}

  List<NrfFixture> findFixtures(
      List<Integer> compIds,
      List<Integer> orgIds,
      List<Integer> gradeIds,
      Instant from,
      Instant to);
}
