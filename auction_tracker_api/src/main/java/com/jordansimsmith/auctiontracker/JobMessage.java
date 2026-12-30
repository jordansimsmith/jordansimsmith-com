package com.jordansimsmith.auctiontracker;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record JobMessage(
    @JsonProperty("job_type") String jobType,
    @JsonProperty("search_id") @Nullable String searchId,
    @JsonProperty("scheduled_at") String scheduledAt) {
  public JobMessage(
      @JsonProperty("job_type") @Nullable String jobType,
      @JsonProperty("search_id") @Nullable String searchId,
      @JsonProperty("scheduled_at") @Nullable String scheduledAt) {
    if (jobType == null) {
      throw new IllegalArgumentException("job message is missing job_type");
    }
    if (scheduledAt == null) {
      throw new IllegalArgumentException("job message is missing scheduled_at");
    }
    this.jobType = jobType;
    this.searchId = searchId;
    this.scheduledAt = scheduledAt;
  }
}
