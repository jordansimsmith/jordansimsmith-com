package com.jordansimsmith.tcginventory.fetchtcg.server;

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
public class FetchTcgAccountItem {
  public static final String DELIMITER = "#";
  public static final String USER_PREFIX = "USER" + DELIMITER;
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String SELLER_USERNAME = "seller_username";
  public static final String CREDENTIALS_UPDATED_AT = "credentials_updated_at";
  public static final String ACCOUNT_SORT_KEY = "FETCHTCG_ACCOUNT";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String sellerUsername;
  private @Nullable Instant credentialsUpdatedAt;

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

  @DynamoDbAttribute(USER)
  public String getUser() {
    return Objects.requireNonNull(user);
  }

  public void setUser(String user) {
    this.user = user;
  }

  @DynamoDbAttribute(SELLER_USERNAME)
  public @Nullable String getSellerUsername() {
    return sellerUsername;
  }

  public void setSellerUsername(String sellerUsername) {
    this.sellerUsername = sellerUsername;
  }

  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(CREDENTIALS_UPDATED_AT)
  public @Nullable Instant getCredentialsUpdatedAt() {
    return credentialsUpdatedAt;
  }

  public void setCredentialsUpdatedAt(Instant credentialsUpdatedAt) {
    this.credentialsUpdatedAt = credentialsUpdatedAt;
  }

  public static String formatPk(String user) {
    return USER_PREFIX + user;
  }

  public static String formatSk() {
    return ACCOUNT_SORT_KEY;
  }

  public static FetchTcgAccountItem create(
      String user, String sellerUsername, Instant credentialsUpdatedAt) {
    var item = new FetchTcgAccountItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk());
    item.setUser(user);
    item.setSellerUsername(sellerUsername);
    item.setCredentialsUpdatedAt(credentialsUpdatedAt);
    return item;
  }
}
