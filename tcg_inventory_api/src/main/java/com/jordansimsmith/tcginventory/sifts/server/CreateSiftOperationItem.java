package com.jordansimsmith.tcginventory.sifts.server;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class CreateSiftOperationItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String OPERATION_ID = "operation_id";
  public static final String SIFT_ID = "sift_id";

  private String pk;
  private String sk;
  private String user;
  private String operationId;
  private String siftId;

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

  @DynamoDbAttribute(OPERATION_ID)
  public String getOperationId() {
    return operationId;
  }

  public void setOperationId(String value) {
    operationId = value;
  }

  @DynamoDbAttribute(SIFT_ID)
  public String getSiftId() {
    return siftId;
  }

  public void setSiftId(String value) {
    siftId = value;
  }

  public static CreateSiftOperationItem create(String user, String operationId, String siftId) {
    var item = new CreateSiftOperationItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(operationId));
    item.setUser(user);
    item.setOperationId(operationId);
    item.setSiftId(siftId);
    return item;
  }

  public static String formatPk(String user) {
    return "USER#" + user + "#SIFT_OPERATIONS";
  }

  public static String formatSk(String operationId) {
    return "CREATE#" + operationId;
  }
}
