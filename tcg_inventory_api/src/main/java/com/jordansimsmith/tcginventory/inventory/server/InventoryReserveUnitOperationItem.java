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
public class InventoryReserveUnitOperationItem {
  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String operationId;
  private @Nullable String reservationId;
  private @Nullable String skuId;
  private @Nullable Integer sequenceNumber;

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

  @DynamoDbAttribute("reservation_id")
  public String getReservationId() {
    return Objects.requireNonNull(reservationId);
  }

  public void setReservationId(String reservationId) {
    this.reservationId = reservationId;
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

  public static InventoryReserveUnitOperationItem create(
      String user, String operationId, String reservationId, String skuId, int sequenceNumber) {
    var item = new InventoryReserveUnitOperationItem();
    item.setPk("USER#" + user + "#INVENTORY");
    item.setSk("OPERATION#RESERVE_UNIT#" + operationId);
    item.setUser(user);
    item.setOperationId(operationId);
    item.setReservationId(reservationId);
    item.setSkuId(skuId);
    item.setSequenceNumber(sequenceNumber);
    return item;
  }
}
