package com.jordansimsmith.footballcalendar;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface SubfootballClient {
  record SubfootballFixture(
      String id,
      String homeTeamName,
      String awayTeamName,
      Instant timestamp,
      @Nullable String venue,
      String address) {}

  List<SubfootballFixture> findFixtures(String teamId);
}
