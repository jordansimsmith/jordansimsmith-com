package com.jordansimsmith.subfootballtracker;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class FakeSubfootballClient implements SubfootballClient {
  private @Nullable String registrationContent;

  @Override
  public String getRegistrationContent() {
    return Objects.requireNonNull(registrationContent);
  }

  public void setRegistrationContent(String registrationContent) {
    this.registrationContent = registrationContent;
  }

  public void reset() {
    registrationContent = null;
  }
}
