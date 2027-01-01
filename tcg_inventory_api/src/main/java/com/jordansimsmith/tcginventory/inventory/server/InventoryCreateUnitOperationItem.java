package com.jordansimsmith.tcginventory.inventory.server;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class InventoryCreateUnitOperationItem {
  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String operationId;
  private @Nullable String skuId;
  private @Nullable Integer sequenceNumber;
  private @Nullable String location;

  @DynamoDbPartitionKey
  @DynamoDbAttribute("pk")
  public String getPk() {
    return Objects.requireNonNull(pk);
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute("sk")
  public String getSk() {
    return Objects.requireNonNull(sk);
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute("user")
  public String getUser() {
    return Objects.requireNonNull(user);
  }

  public void setUser(String user) {
    this.user = user;
  }

  @DynamoDbAttribute("operation_id")
  public String getOperationId() {
    return Objects.requireNonNull(operationId);
  }

  public void setOperationId(String operationId) {
    this.operationId = operationId;
  }

  @DynamoDbAttribute("sku_id")
  public String getSkuId() {
    return Objects.requireNonNull(skuId);
  }

  public void setSkuId(String skuId) {
    this.skuId = skuId;
  }

  @DynamoDbAttribute("sequence_number")
  public Integer getSequenceNumber() {
    return Objects.requireNonNull(sequenceNumber);
  }

  public void setSequenceNumber(Integer sequenceNumber) {
    this.sequenceNumber = sequenceNumber;
  }

  @DynamoDbAttribute("location")
  public String getLocation() {
    return Objects.requireNonNull(location);
  }

  public void setLocation(String location) {
    this.location = location;
  }

  public static InventoryCreateUnitOperationItem create(
      String user, String operationId, String skuId, int sequenceNumber, String location) {
    var item = new InventoryCreateUnitOperationItem();
    item.setPk("USER#" + user + "#INVENTORY");
    item.setSk("OPERATION#CREATE_UNIT#" + operationId);
    item.setUser(user);
    item.setOperationId(operationId);
    item.setSkuId(skuId);
    item.setSequenceNumber(sequenceNumber);
    item.setLocation(location);
    return item;
  }
}
