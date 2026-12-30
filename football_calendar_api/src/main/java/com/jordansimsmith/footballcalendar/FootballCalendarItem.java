package com.jordansimsmith.footballcalendar;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class FootballCalendarItem {
  public static final String DELIMITER = "#";
  public static final String TEAM_PREFIX = "TEAM" + DELIMITER;
  public static final String MATCH_PREFIX = "MATCH" + DELIMITER;

  private static final String PK = "pk";
  private static final String SK = "sk";
  private static final String HOME_TEAM = "home_team";
  private static final String AWAY_TEAM = "away_team";
  private static final String TIMESTAMP = "timestamp";
  private static final String VENUE = "venue";
  private static final String ADDRESS = "address";
  private static final String LATITUDE = "latitude";
  private static final String LONGITUDE = "longitude";
  private static final String STATUS = "status";
  private static final String MATCH_ID = "match_id";
  private static final String TEAM = "team";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String homeTeam;
  private @Nullable String awayTeam;
  private @Nullable Instant timestamp;
  private @Nullable String venue;
  private @Nullable String address;
  private @Nullable Double latitude;
  private @Nullable Double longitude;
  private @Nullable String status;
  private @Nullable String matchId;
  private @Nullable String team;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return Objects.requireNonNull(pk);
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return Objects.requireNonNull(sk);
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute(HOME_TEAM)
  public String getHomeTeam() {
    return Objects.requireNonNull(homeTeam);
  }

  public void setHomeTeam(String homeTeam) {
    this.homeTeam = homeTeam;
  }

  @DynamoDbAttribute(AWAY_TEAM)
  public String getAwayTeam() {
    return Objects.requireNonNull(awayTeam);
  }

  public void setAwayTeam(String awayTeam) {
    this.awayTeam = awayTeam;
  }

  @DynamoDbAttribute(TIMESTAMP)
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  public Instant getTimestamp() {
    return Objects.requireNonNull(timestamp);
  }

  public void setTimestamp(Instant timestamp) {
    this.timestamp = timestamp;
  }

  @DynamoDbAttribute(VENUE)
  public @Nullable String getVenue() {
    return venue;
  }

  public void setVenue(@Nullable String venue) {
    this.venue = venue;
  }

  @DynamoDbAttribute(ADDRESS)
  public @Nullable String getAddress() {
    return address;
  }

  public void setAddress(@Nullable String address) {
    this.address = address;
  }

  @DynamoDbAttribute(LATITUDE)
  public @Nullable Double getLatitude() {
    return latitude;
  }

  public void setLatitude(@Nullable Double latitude) {
    this.latitude = latitude;
  }

  @DynamoDbAttribute(LONGITUDE)
  public @Nullable Double getLongitude() {
    return longitude;
  }

  public void setLongitude(@Nullable Double longitude) {
    this.longitude = longitude;
  }

  @DynamoDbAttribute(STATUS)
  public @Nullable String getStatus() {
    return status;
  }

  public void setStatus(@Nullable String status) {
    this.status = status;
  }

  @DynamoDbAttribute(MATCH_ID)
  public String getMatchId() {
    return Objects.requireNonNull(matchId);
  }

  public void setMatchId(String matchId) {
    this.matchId = matchId;
  }

  @DynamoDbAttribute(TEAM)
  public String getTeam() {
    return Objects.requireNonNull(team);
  }

  public void setTeam(String team) {
    this.team = team;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    FootballCalendarItem that = (FootballCalendarItem) o;
    return Objects.equals(pk, that.pk)
        && Objects.equals(sk, that.sk)
        && Objects.equals(homeTeam, that.homeTeam)
        && Objects.equals(awayTeam, that.awayTeam)
        && Objects.equals(timestamp, that.timestamp)
        && Objects.equals(venue, that.venue)
        && Objects.equals(address, that.address)
        && Objects.equals(latitude, that.latitude)
        && Objects.equals(longitude, that.longitude)
        && Objects.equals(status, that.status)
        && Objects.equals(matchId, that.matchId)
        && Objects.equals(team, that.team);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        pk, sk, homeTeam, awayTeam, timestamp, venue, address, latitude, longitude, status, matchId,
        team);
  }

  public static String formatPk(String team) {
    return TEAM_PREFIX + team;
  }

  public static String formatSk(String matchId) {
    return MATCH_PREFIX + matchId;
  }

  public static FootballCalendarItem create(
      String team,
      String matchId,
      String homeTeam,
      String awayTeam,
      Instant timestamp,
      @Nullable String venue,
      @Nullable String address,
      @Nullable Double latitude,
      @Nullable Double longitude,
      @Nullable String status) {
    FootballCalendarItem item = new FootballCalendarItem();
    item.setPk(formatPk(team));
    item.setSk(formatSk(matchId));
    item.setTeam(team);
    item.setMatchId(matchId);
    item.setHomeTeam(homeTeam);
    item.setAwayTeam(awayTeam);
    item.setTimestamp(timestamp);
    item.setVenue(venue);
    item.setAddress(address);
    item.setLatitude(latitude);
    item.setLongitude(longitude);
    item.setStatus(status);
    return item;
  }
}
