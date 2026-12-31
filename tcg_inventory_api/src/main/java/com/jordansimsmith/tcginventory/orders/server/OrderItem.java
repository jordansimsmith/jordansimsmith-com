package com.jordansimsmith.tcginventory.orders.server;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class OrderItem {
  public static final String DELIMITER = "#";
  public static final String USER_PREFIX = "USER" + DELIMITER;
  public static final String ORDER_PREFIX = "ORDER" + DELIMITER;
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String ORDER_ID = "order_id";
  public static final String STATUS = "status";
  public static final String FETCHTCG_STATUS = "fetchtcg_status";
  public static final String FETCHTCG_CONFIRMED_PAYMENT_RECEIVED =
      "fetchtcg_confirmed_payment_received";
  public static final String DELIVERY_MODE = "delivery_mode";
  public static final String BUYER_NAME = "buyer_name";
  public static final String DELIVERY_INSTRUCTIONS = "delivery_instructions";
  public static final String POSTAGE_OPTION = "postage_option";
  public static final String TOTAL_PRICE = "total_price";
  public static final String TRACKING_NUMBER = "tracking_number";
  public static final String ROW_COUNT = "row_count";
  public static final String ACCEPTED_AT = "accepted_at";
  public static final String CREATED_AT = "created_at";
  public static final String UPDATED_AT = "updated_at";

  private String pk;
  private String sk;
  private String orderId;
  private String status;
  private String fetchtcgStatus;
  private Boolean fetchtcgConfirmedPaymentReceived;
  private String deliveryMode;
  private String buyerName;
  private String deliveryInstructions;
  private String postageOption;
  private String totalPrice;
  private String trackingNumber;
  private Integer rowCount;
  private Instant acceptedAt;
  private Instant createdAt;
  private Instant updatedAt;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return pk;
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return sk;
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute(ORDER_ID)
  public String getOrderId() {
    return orderId;
  }

  public void setOrderId(@Nullable String orderId) {
    this.orderId = orderId;
  }

  @DynamoDbAttribute(STATUS)
  public String getStatus() {
    return status;
  }

  public void setStatus(@Nullable String status) {
    this.status = status;
  }

  @Nullable
  @DynamoDbAttribute(FETCHTCG_STATUS)
  public String getFetchtcgStatus() {
    return fetchtcgStatus;
  }

  public void setFetchtcgStatus(@Nullable String fetchtcgStatus) {
    this.fetchtcgStatus = fetchtcgStatus;
  }

  @Nullable
  @DynamoDbAttribute(FETCHTCG_CONFIRMED_PAYMENT_RECEIVED)
  public Boolean getFetchtcgConfirmedPaymentReceived() {
    return fetchtcgConfirmedPaymentReceived;
  }

  public void setFetchtcgConfirmedPaymentReceived(
      @Nullable Boolean fetchtcgConfirmedPaymentReceived) {
    this.fetchtcgConfirmedPaymentReceived = fetchtcgConfirmedPaymentReceived;
  }

  @Nullable
  @DynamoDbAttribute(DELIVERY_MODE)
  public String getDeliveryMode() {
    return deliveryMode;
  }

  public void setDeliveryMode(@Nullable String deliveryMode) {
    this.deliveryMode = deliveryMode;
  }

  @Nullable
  @DynamoDbAttribute(BUYER_NAME)
  public String getBuyerName() {
    return buyerName;
  }

  public void setBuyerName(@Nullable String buyerName) {
    this.buyerName = buyerName;
  }

  @Nullable
  @DynamoDbAttribute(DELIVERY_INSTRUCTIONS)
  public String getDeliveryInstructions() {
    return deliveryInstructions;
  }

  public void setDeliveryInstructions(@Nullable String deliveryInstructions) {
    this.deliveryInstructions = deliveryInstructions;
  }

  @Nullable
  @DynamoDbAttribute(POSTAGE_OPTION)
  public String getPostageOption() {
    return postageOption;
  }

  public void setPostageOption(@Nullable String postageOption) {
    this.postageOption = postageOption;
  }

  @Nullable
  @DynamoDbAttribute(TOTAL_PRICE)
  public String getTotalPrice() {
    return totalPrice;
  }

  public void setTotalPrice(@Nullable String totalPrice) {
    this.totalPrice = totalPrice;
  }

  @Nullable
  @DynamoDbAttribute(TRACKING_NUMBER)
  public String getTrackingNumber() {
    return trackingNumber;
  }

  public void setTrackingNumber(@Nullable String trackingNumber) {
    this.trackingNumber = trackingNumber;
  }

  @DynamoDbAttribute(ROW_COUNT)
  public Integer getRowCount() {
    return rowCount;
  }

  public void setRowCount(Integer rowCount) {
    this.rowCount = rowCount;
  }

  @Nullable
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(ACCEPTED_AT)
  public Instant getAcceptedAt() {
    return acceptedAt;
  }

  public void setAcceptedAt(@Nullable Instant acceptedAt) {
    this.acceptedAt = acceptedAt;
  }

  @Nullable
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(CREATED_AT)
  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(@Nullable Instant createdAt) {
    this.createdAt = createdAt;
  }

  @Nullable
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(UPDATED_AT)
  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(@Nullable Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public static String formatPk(String user) {
    return USER_PREFIX + user;
  }

  public static String formatSk(String orderId) {
    return ORDER_PREFIX + "0".repeat(Math.max(0, 20 - orderId.length())) + orderId;
  }

  public static OrderItem create(
      String user,
      String orderId,
      String status,
      @Nullable String fetchtcgStatus,
      @Nullable Boolean fetchtcgConfirmedPaymentReceived,
      @Nullable String deliveryMode,
      @Nullable String buyerName,
      @Nullable String deliveryInstructions,
      @Nullable String postageOption,
      @Nullable String totalPrice,
      int rowCount,
      Instant acceptedAt,
      Instant createdAt) {
    var item = new OrderItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(orderId));
    item.setOrderId(orderId);
    item.setStatus(status);
    item.setFetchtcgStatus(fetchtcgStatus);
    item.setFetchtcgConfirmedPaymentReceived(fetchtcgConfirmedPaymentReceived);
    item.setDeliveryMode(deliveryMode);
    item.setBuyerName(buyerName);
    item.setDeliveryInstructions(deliveryInstructions);
    item.setPostageOption(postageOption);
    item.setTotalPrice(totalPrice);
    item.setRowCount(rowCount);
    item.setAcceptedAt(acceptedAt);
    item.setCreatedAt(createdAt);
    item.setUpdatedAt(createdAt);
    return item;
  }
}
