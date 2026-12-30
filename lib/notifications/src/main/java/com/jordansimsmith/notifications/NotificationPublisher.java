package com.jordansimsmith.notifications;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface NotificationPublisher {
  void publish(String topic, String subject, String message);
}
