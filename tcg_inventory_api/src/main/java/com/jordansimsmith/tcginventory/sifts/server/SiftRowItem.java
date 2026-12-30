package com.jordansimsmith.tcginventory.sifts.server;

import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class SiftRowItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String SIFT_ID = "sift_id";
  public static final String POSITION = "position";
  public static final String NAME = "name";
  public static final String SET_CODE = "set_code";
  public static final String SET_NAME = "set_name";
  public static final String COLLECTOR_NUMBER = "collector_number";
  public static final String FINISH = "finish";
  public static final String EXTERNAL_ID = "external_id";
  public static final String PURCHASE_PRICE = "purchase_price";
  public static final String ROW_PREFIX = "ROW#";

  private String pk;
  private String sk;
  private String user;
  private String siftId;
  private Integer position;
  private String name;
  private String setCode;
  private String setName;
  private String collectorNumber;
  private String finish;
  private String externalId;
  private String purchasePrice;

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

  @DynamoDbAttribute(POSITION)
  public Integer getPosition() {
    return position;
  }

  public void setPosition(Integer value) {
    position = value;
  }

  @DynamoDbAttribute(NAME)
  public String getName() {
    return name;
  }

  public void setName(String value) {
    name = value;
  }

  @DynamoDbAttribute(SET_CODE)
  public String getSetCode() {
    return setCode;
  }

  public void setSetCode(String value) {
    setCode = value;
  }

  @DynamoDbAttribute(SET_NAME)
  public String getSetName() {
    return setName;
  }

  public void setSetName(String value) {
    setName = value;
  }

  @DynamoDbAttribute(COLLECTOR_NUMBER)
  public String getCollectorNumber() {
    return collectorNumber;
  }

  public void setCollectorNumber(String value) {
    collectorNumber = value;
  }

  @DynamoDbAttribute(FINISH)
  public String getFinish() {
    return finish;
  }

  public void setFinish(String value) {
    finish = value;
  }

  @DynamoDbAttribute(EXTERNAL_ID)
  public String getExternalId() {
    return externalId;
  }

  public void setExternalId(String value) {
    externalId = value;
  }

  @Nullable
  @DynamoDbAttribute(PURCHASE_PRICE)
  public String getPurchasePrice() {
    return purchasePrice;
  }

  public void setPurchasePrice(@Nullable String value) {
    purchasePrice = value;
  }

  public static SiftRowItem create(
      String user,
      String siftId,
      int position,
      String name,
      String setCode,
      String setName,
      String collectorNumber,
      String finish,
      String externalId,
      @Nullable String purchasePrice) {
    var item = new SiftRowItem();
    item.setPk(formatPk(user, siftId));
    item.setSk(formatSk(position));
    item.setUser(user);
    item.setSiftId(siftId);
    item.setPosition(position);
    item.setName(name);
    item.setSetCode(setCode);
    item.setSetName(setName);
    item.setCollectorNumber(collectorNumber);
    item.setFinish(finish);
    item.setExternalId(externalId);
    item.setPurchasePrice(purchasePrice);
    return item;
  }

  public static String formatPk(String user, String siftId) {
    return "USER#" + user + "#SIFT#" + siftId;
  }

  public static String formatSk(int position) {
    return ROW_PREFIX + String.format("%010d", position);
  }
}
