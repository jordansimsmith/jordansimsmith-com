package com.jordansimsmith.footballcalendar;

import biweekly.Biweekly;
import biweekly.component.VEvent;
import biweekly.property.Description;
import com.jordansimsmith.footballcalendar.SubfootballClient.SubfootballFixture;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class BiweeklySubfootballClient implements SubfootballClient {
  private static final String CALENDAR_PATH = "/teams/calendar/";

  private final HttpClient httpClient;
  private final URI baseUri;

  public BiweeklySubfootballClient(HttpClient httpClient, URI baseUri) {
    this.httpClient = httpClient;
    this.baseUri = baseUri;
  }

  @Override
  public List<SubfootballFixture> findFixtures(String teamId) {
    try {
      return doGetFixtures(teamId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private List<SubfootballFixture> doGetFixtures(String teamId)
      throws IOException, InterruptedException {
    var icalContent = fetchIcal(teamId);
    var calendars = Biweekly.parse(icalContent).all();

    var fixtures = new ArrayList<SubfootballFixture>();

    for (var calendar : calendars) {
      for (var event : calendar.getEvents()) {
        var fixture = parseEvent(event);
        if (fixture != null) {
          fixtures.add(fixture);
        }
      }
    }

    return fixtures;
  }

  private String fetchIcal(String teamId) throws IOException, InterruptedException {
    var url = baseUri.resolve(CALENDAR_PATH + teamId);
    var request =
        HttpRequest.newBuilder()
            .uri(url)
            .header("Accept", "text/calendar")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like"
                    + " Gecko) Chrome/142.0.0.0 Safari/537.36")
            .GET()
            .build();

    var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() != 200) {
      throw new RuntimeException("Failed to fetch iCal: " + response.statusCode());
    }

    return response.body();
  }

  private @Nullable SubfootballFixture parseEvent(VEvent event) {
    var uid = event.getUid();
    if (uid == null || uid.getValue() == null) {
      return null;
    }

    var summary = event.getSummary();
    if (summary == null || summary.getValue() == null) {
      return null;
    }

    var dtStart = event.getDateStart();
    if (dtStart == null || dtStart.getValue() == null) {
      return null;
    }

    var location = event.getLocation();
    if (location == null || location.getValue() == null) {
      return null;
    }

    var summaryText = summary.getValue();
    var teams = parseTeamsFromSummary(summaryText);
    if (teams == null) {
      return null;
    }

    var timestamp = dtStart.getValue().toInstant();
    var address = location.getValue();

    var description = event.getDescription();
    var venue = parseFieldFromDescription(description);

    // subfootball regenerates iCal UIDs on each fetch, so we derive a stable id from
    // content fields to avoid false change notifications from id rotation
    var date = timestamp.atZone(ZoneId.of("Pacific/Auckland")).toLocalDate();
    var idInput = (teams[0] + "\0" + teams[1] + "\0" + date).getBytes(StandardCharsets.UTF_8);
    var id = UUID.nameUUIDFromBytes(idInput).toString();

    return new SubfootballFixture(id, teams[0], teams[1], timestamp, venue, address);
  }

  private String @Nullable [] parseTeamsFromSummary(String summary) {
    var parts = summary.split(" vs ");
    if (parts.length != 2) {
      return null;
    }

    var homeTeam = parts[0].trim();
    var awayTeam = parts[1].trim();

    var dashIndex = homeTeam.indexOf(" - ");
    if (dashIndex != -1) {
      homeTeam = homeTeam.substring(dashIndex + 3).trim();
    }

    return new String[] {homeTeam, awayTeam};
  }

  private @Nullable String parseFieldFromDescription(@Nullable Description description) {
    if (description == null || description.getValue() == null) {
      return null;
    }

    var descriptionText = description.getValue();
    var lines = descriptionText.split("\\n");

    for (var line : lines) {
      if (line.startsWith("Field: ")) {
        var fieldName = line.substring("Field: ".length()).trim();
        return "Field " + fieldName;
      }
    }

    return null;
  }
}
