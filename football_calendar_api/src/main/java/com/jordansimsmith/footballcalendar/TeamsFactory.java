package com.jordansimsmith.footballcalendar;

import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TeamsFactory {
  record NorthernRegionalFootballTeam(
      String id, String nameMatcher, int compId, int orgId, int gradeId, int seasonYear) {}

  record FootballFixTeam(
      String id,
      String nameMatcher,
      String venueId,
      String leagueId,
      String seasonId,
      String divisionId,
      String address) {}

  record SubfootballTeam(String id, String teamId, String address) {}

  List<NorthernRegionalFootballTeam> findNorthernRegionalFootballTeams();

  List<FootballFixTeam> findFootballFixTeams();

  List<SubfootballTeam> findSubfootballTeams();

  Set<String> findTeamIds();
}
