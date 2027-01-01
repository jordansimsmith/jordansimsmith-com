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
public class InventoryReservationItem {
  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String reservationId;
  private @Nullable String skuId;
  private @Nullable Integer sequenceNumber;
  private @Nullable String status;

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

  @DynamoDbAttribute("status")
  public String getStatus() {
    return Objects.requireNonNull(status);
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public static InventoryReservationItem create(
      String user, String reservationId, String skuId, int sequenceNumber, String status) {
    var item = new InventoryReservationItem();
    item.setPk("USER#" + user + "#INVENTORY");
    item.setSk("RESERVATION#" + reservationId + "#SKU#" + skuId + "#UNIT#" + sequenceNumber);
    item.setUser(user);
    item.setReservationId(reservationId);
    item.setSkuId(skuId);
    item.setSequenceNumber(sequenceNumber);
    item.setStatus(status);
    return item;
  }
}
