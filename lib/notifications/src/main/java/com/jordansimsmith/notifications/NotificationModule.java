package com.jordansimsmith.notifications;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.http.crt.AwsCrtHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;

@Module
@NullMarked
public class NotificationModule {
  @Provides
  @Singleton
  NotificationPublisher notificationPublisher() {
    var snsClient =
        SnsClient.builder()
            .region(Region.of(System.getenv("AWS_REGION")))
            .httpClientBuilder(AwsCrtHttpClient.builder())
            .build();
    return new SnsNotificationPublisher(snsClient);
  }
}
