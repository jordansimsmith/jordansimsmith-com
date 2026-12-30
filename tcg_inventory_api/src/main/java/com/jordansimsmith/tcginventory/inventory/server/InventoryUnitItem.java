package com.jordansimsmith.tcginventory.inventory.server;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondarySortKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class InventoryUnitItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String SEQUENCE_NUMBER = "sequence_number";
  public static final String STATUS = "status";
  public static final String GAME = "game";
  public static final String RESERVATION_ID = "reservation_id";
  public static final String GSI3PK = "gsi3pk";
  public static final String GSI3_NAME = "gsi3";
  public static final String PHOTOS = "photos";
  public static final String CREATED_AT = "created_at";
  public static final String UPDATED_AT = "updated_at";
  public static final String UNIT_PREFIX = "UNIT#";

  private String pk;
  private String sk;
  private Integer sequenceNumber;
  private String status;
  private String game;
  private String reservationId;
  private String gsi3pk;
  private List<PhotoItem> photos;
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

  @DynamoDbSecondarySortKey(indexNames = GSI3_NAME)
  @DynamoDbAttribute(SEQUENCE_NUMBER)
  public Integer getSequenceNumber() {
    return sequenceNumber;
  }

  public void setSequenceNumber(@Nullable Integer sequenceNumber) {
    this.sequenceNumber = sequenceNumber;
  }

  @DynamoDbAttribute(STATUS)
  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  @DynamoDbAttribute(GAME)
  public String getGame() {
    return game;
  }

  public void setGame(@Nullable String game) {
    this.game = game;
  }

  @DynamoDbAttribute(RESERVATION_ID)
  public String getReservationId() {
    return reservationId;
  }

  public void setReservationId(@Nullable String reservationId) {
    this.reservationId = reservationId;
  }

  @DynamoDbSecondaryPartitionKey(indexNames = GSI3_NAME)
  @DynamoDbAttribute(GSI3PK)
  public String getGsi3pk() {
    return gsi3pk;
  }

  public void setGsi3pk(@Nullable String gsi3pk) {
    this.gsi3pk = gsi3pk;
  }

  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(CREATED_AT)
  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(@Nullable Instant createdAt) {
    this.createdAt = createdAt;
  }

  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(UPDATED_AT)
  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(@Nullable Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  @DynamoDbAttribute(PHOTOS)
  public List<PhotoItem> getPhotos() {
    return photos;
  }

  public void setPhotos(@Nullable List<PhotoItem> photos) {
    this.photos = photos;
  }

  public static String formatPk(String user, String skuId) {
    return "USER#" + user + "#SKU#" + skuId;
  }

  public static InventoryUnitItem create(
      String user,
      String game,
      String skuId,
      int sequenceNumber,
      String status,
      Instant createdAt) {
    var item = new InventoryUnitItem();
    item.setPk(formatPk(user, skuId));
    item.setSk(formatSk(sequenceNumber));
    item.setGame(game);
    item.setSequenceNumber(sequenceNumber);
    item.setGsi3pk(formatGsi3pk(user, game));
    item.setStatus(status);
    item.setCreatedAt(createdAt);
    return item;
  }

  public static String formatSk(int sequenceNumber) {
    return UNIT_PREFIX + "%010d".formatted(sequenceNumber);
  }

  public static String formatGsi3pk(String user, String game) {
    return "USER#" + user + "#UNITS#" + game;
  }

  @DynamoDbBean
  public static class PhotoItem {
    public static final String PHOTO_ID = "photo_id";

    private String photoId;

    @DynamoDbAttribute(PHOTO_ID)
    public String getPhotoId() {
      return photoId;
    }

    public void setPhotoId(String photoId) {
      this.photoId = photoId;
    }

    public static PhotoItem create(String photoId) {
      var photo = new PhotoItem();
      photo.setPhotoId(photoId);
      return photo;
    }
  }
}
