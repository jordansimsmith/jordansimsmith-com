package com.jordansimsmith.queue;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface QueueClient<T> {
  void send(T message);

  void send(T message, String messageGroupId);

  void send(T message, String messageGroupId, String messageDeduplicationId);
}
