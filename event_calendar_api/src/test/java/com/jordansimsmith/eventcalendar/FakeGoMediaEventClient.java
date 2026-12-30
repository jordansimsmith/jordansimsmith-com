package com.jordansimsmith.eventcalendar;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FakeGoMediaEventClient implements GoMediaEventClient {
  private final List<GoMediaEvent> events = new ArrayList<>();

  @Override
  public List<GoMediaEvent> findEvents() {
    return events;
  }

  public void addEvent(GoMediaEvent event) {
    this.events.add(event);
  }

  public void reset() {
    events.clear();
  }
}
