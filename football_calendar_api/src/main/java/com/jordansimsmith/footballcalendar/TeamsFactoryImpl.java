package com.jordansimsmith.footballcalendar;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class TeamsFactoryImpl implements TeamsFactory {
  private static final NorthernRegionalFootballTeam NRF_FLAMINGOS_LEAGUE =
      new NorthernRegionalFootballTeam("Flamingos", "flamingo", 12869, 9701, 721150, 2026);

  private static final NorthernRegionalFootballTeam NRF_FLAMINGOS_CUP =
      new NorthernRegionalFootballTeam("Flamingos", "flamingo", 13141, 9701, 721173, 2026);

  private static final FootballFixTeam FOOTBALL_FIX_FLAMINGOS_SEVENS =
      new FootballFixTeam(
          "Flamingos Sevens",
          "flamingoes",
          "9",
          "133",
          "96",
          "6562",
          "46 Michaels Avenue, Ellerslie, Auckland");

  private static final SubfootballTeam SUBFOOTBALL_MAN_I_LOVE_FOOTBALL =
      new SubfootballTeam("Man I Love Football", "4517", "Park Road, Parnell, Auckland 1010");

  @Override
  public List<NorthernRegionalFootballTeam> findNorthernRegionalFootballTeams() {
    return List.of(NRF_FLAMINGOS_LEAGUE, NRF_FLAMINGOS_CUP);
  }

  @Override
  public List<FootballFixTeam> findFootballFixTeams() {
    return List.of(FOOTBALL_FIX_FLAMINGOS_SEVENS);
  }

  @Override
  public List<SubfootballTeam> findSubfootballTeams() {
    return List.of(SUBFOOTBALL_MAN_I_LOVE_FOOTBALL);
  }

  @Override
  public Set<String> findTeamIds() {
    var teamIds = new HashSet<String>();
    teamIds.addAll(
        findNorthernRegionalFootballTeams().stream()
            .map(NorthernRegionalFootballTeam::id)
            .collect(Collectors.toSet()));
    teamIds.addAll(
        findFootballFixTeams().stream().map(FootballFixTeam::id).collect(Collectors.toSet()));
    teamIds.addAll(
        findSubfootballTeams().stream().map(SubfootballTeam::id).collect(Collectors.toSet()));
    return teamIds;
  }
}
