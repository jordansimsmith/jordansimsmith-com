package com.jordansimsmith.pricetracker;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record JobMessage(
    @JsonProperty("job_type") String jobType,
    @JsonProperty("product_id") @Nullable String productId,
    @JsonProperty("scheduled_at") String scheduledAt) {
  public JobMessage(
      @JsonProperty("job_type") @Nullable String jobType,
      @JsonProperty("product_id") @Nullable String productId,
      @JsonProperty("scheduled_at") @Nullable String scheduledAt) {
    if (jobType == null) {
      throw new IllegalArgumentException("job message is missing job_type");
    }
    if (scheduledAt == null) {
      throw new IllegalArgumentException("job message is missing scheduled_at");
    }
    this.jobType = jobType;
    this.productId = productId;
    this.scheduledAt = scheduledAt;
  }
}
