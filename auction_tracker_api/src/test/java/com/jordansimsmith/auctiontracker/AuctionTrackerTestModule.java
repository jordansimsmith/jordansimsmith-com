package com.jordansimsmith.auctiontracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.llm.FakeLlmClient;
import com.jordansimsmith.llm.LlmClient;
import com.jordansimsmith.prompts.ClasspathPromptRegistry;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class AuctionTrackerTestModule {
  @Provides
  @Singleton
  DynamoDbTable<AuctionTrackerItem> auctionTrackerTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(AuctionTrackerItem.class);
    return dynamoDbEnhancedClient.table("auction_tracker", schema);
  }

  @Provides
  @Singleton
  FakeExcludedSellerUsernameFactory fakeExcludedSellerUsernameFactory() {
    return new FakeExcludedSellerUsernameFactory();
  }

  @Provides
  @Singleton
  ExcludedSellerUsernameFactory excludedSellerUsernameFactory(
      FakeExcludedSellerUsernameFactory fakeExcludedSellerUsernameFactory) {
    return fakeExcludedSellerUsernameFactory;
  }

  @Provides
  @Singleton
  FakeSearchFactory fakeSearchFactory() {
    return new FakeSearchFactory();
  }

  @Provides
  @Singleton
  SearchFactory searchFactory(FakeSearchFactory fakeSearchFactory) {
    return fakeSearchFactory;
  }

  @Provides
  @Singleton
  FakeTradeMeClient fakeTradeMeClient() {
    return new FakeTradeMeClient();
  }

  @Provides
  @Singleton
  TradeMeClient tradeMeClient(FakeTradeMeClient fakeTradeMeClient) {
    return fakeTradeMeClient;
  }

  @Provides
  @Singleton
  ListingFingerprinter listingFingerprinter() {
    return new Sha256ListingFingerprinter();
  }

  @Provides
  @Singleton
  FakeLlmClient fakeLlmClient() {
    return new FakeLlmClient();
  }

  @Provides
  @Singleton
  LlmClient llmClient(FakeLlmClient fakeLlmClient) {
    return fakeLlmClient;
  }

  @Provides
  @Singleton
  ListingJudge listingJudge(LlmClient llmClient) {
    return new LlmListingJudge(new ClasspathPromptRegistry(), llmClient, new ObjectMapper());
  }
}
