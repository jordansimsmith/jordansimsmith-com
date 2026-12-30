package com.jordansimsmith.tcginventory.sifts.server;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class SiftItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String SIFT_ID = "sift_id";
  public static final String GAME = "game";
  public static final String FILENAME = "filename";
  public static final String ROW_COUNT = "row_count";
  public static final String PRICE_THRESHOLD = "price_threshold";
  public static final String PRICE_CURRENCY = "price_currency";
  public static final String CREATED_AT = "created_at";
  public static final String SIFT_PREFIX = "SIFT#";

  private String pk;
  private String sk;
  private String user;
  private String siftId;
  private String game;
  private String filename;
  private Integer rowCount;
  private String priceThreshold;
  private String priceCurrency;
  private Instant createdAt;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return pk;
  }

  public void setPk(String value) {
    pk = value;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return sk;
  }

  public void setSk(String value) {
    sk = value;
  }

  @DynamoDbAttribute(USER)
  public String getUser() {
    return user;
  }

  public void setUser(String value) {
    user = value;
  }

  @DynamoDbAttribute(SIFT_ID)
  public String getSiftId() {
    return siftId;
  }

  public void setSiftId(String value) {
    siftId = value;
  }

  @DynamoDbAttribute(GAME)
  public String getGame() {
    return game;
  }

  public void setGame(String value) {
    game = value;
  }

  @Nullable
  @DynamoDbAttribute(FILENAME)
  public String getFilename() {
    return filename;
  }

  public void setFilename(@Nullable String value) {
    filename = value;
  }

  @DynamoDbAttribute(ROW_COUNT)
  public Integer getRowCount() {
    return rowCount;
  }

  public void setRowCount(Integer value) {
    rowCount = value;
  }

  @DynamoDbAttribute(PRICE_THRESHOLD)
  public String getPriceThreshold() {
    return priceThreshold;
  }

  public void setPriceThreshold(String value) {
    priceThreshold = value;
  }

  @DynamoDbAttribute(PRICE_CURRENCY)
  public String getPriceCurrency() {
    return priceCurrency;
  }

  public void setPriceCurrency(String value) {
    priceCurrency = value;
  }

  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(CREATED_AT)
  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant value) {
    createdAt = value;
  }

  public static SiftItem create(
      String user,
      String game,
      String siftId,
      @Nullable String filename,
      int rowCount,
      String priceThreshold,
      String priceCurrency,
      Instant createdAt) {
    var item = new SiftItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(siftId));
    item.setUser(user);
    item.setSiftId(siftId);
    item.setGame(game);
    item.setFilename(filename);
    item.setRowCount(rowCount);
    item.setPriceThreshold(priceThreshold);
    item.setPriceCurrency(priceCurrency);
    item.setCreatedAt(createdAt);
    return item;
  }

  public static String formatPk(String user) {
    return "USER#" + user;
  }

  public static String formatSk(String siftId) {
    return SIFT_PREFIX + siftId;
  }
}
