package com.jordansimsmith.tcginventory.inventory.server;

import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondarySortKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class InventorySkuItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER_PREFIX = "USER#";
  public static final String SORT_KEY = "SKU";
  public static final String GAME = "game";
  public static final String SKU_ID = "sku_id";
  public static final String EXTERNAL_ID = "external_id";
  public static final String NAME = "name";
  public static final String SET_CODE = "set_code";
  public static final String SET_NAME = "set_name";
  public static final String COLLECTOR_NUMBER = "collector_number";
  public static final String FINISH = "finish";
  public static final String CONDITION = "condition";
  public static final String SUGGESTED_PRICE = "suggested_price";
  public static final String FETCHTCG_CARD_ID = "fetchtcg_card_id";
  public static final String FETCHTCG_SET_ID = "fetchtcg_set_id";
  public static final String VERSION = "version";
  public static final String DIRTY = "dirty";
  public static final String GSI1PK = "gsi1pk";
  public static final String GSI1SK = "gsi1sk";
  public static final String GSI2PK = "gsi2pk";
  public static final String GSI2SK = "gsi2sk";
  public static final String GSI1_NAME = "gsi1";
  public static final String GSI2_NAME = "gsi2";
  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String game;
  private @Nullable String skuId;
  private @Nullable String externalId;
  private @Nullable String name;
  private @Nullable String setCode;
  private @Nullable String setName;
  private @Nullable String collectorNumber;
  private @Nullable String finish;
  private @Nullable String condition;
  private @Nullable String suggestedPrice;
  private @Nullable String fetchtcgCardId;
  private @Nullable Integer fetchtcgSetId;
  private @Nullable Integer version;
  private @Nullable Boolean dirty;
  private @Nullable String gsi1pk;
  private @Nullable String gsi1sk;
  private @Nullable String gsi2pk;
  private @Nullable String gsi2sk;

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

  @DynamoDbAttribute(GAME)
  public String getGame() {
    return Objects.requireNonNull(game);
  }

  public void setGame(String game) {
    this.game = game;
  }

  @DynamoDbAttribute(SKU_ID)
  public String getSkuId() {
    return Objects.requireNonNull(skuId);
  }

  public void setSkuId(String skuId) {
    this.skuId = skuId;
  }

  @DynamoDbAttribute(EXTERNAL_ID)
  public String getExternalId() {
    return Objects.requireNonNull(externalId);
  }

  public void setExternalId(String externalId) {
    this.externalId = externalId;
  }

  @DynamoDbAttribute(NAME)
  public String getName() {
    return Objects.requireNonNull(name);
  }

  public void setName(String name) {
    this.name = name;
  }

  @DynamoDbAttribute(SET_CODE)
  public @Nullable String getSetCode() {
    return setCode;
  }

  public void setSetCode(@Nullable String setCode) {
    this.setCode = setCode;
  }

  @DynamoDbAttribute(SET_NAME)
  public String getSetName() {
    return Objects.requireNonNull(setName);
  }

  public void setSetName(String setName) {
    this.setName = setName;
  }

  @DynamoDbAttribute(COLLECTOR_NUMBER)
  public String getCollectorNumber() {
    return Objects.requireNonNull(collectorNumber);
  }

  public void setCollectorNumber(String collectorNumber) {
    this.collectorNumber = collectorNumber;
  }

  @DynamoDbAttribute(FINISH)
  public String getFinish() {
    return Objects.requireNonNull(finish);
  }

  public void setFinish(String finish) {
    this.finish = finish;
  }

  @DynamoDbAttribute(CONDITION)
  public String getCondition() {
    return Objects.requireNonNull(condition);
  }

  public void setCondition(String condition) {
    this.condition = condition;
  }

  @DynamoDbAttribute(SUGGESTED_PRICE)
  public @Nullable String getSuggestedPrice() {
    return suggestedPrice;
  }

  public void setSuggestedPrice(@Nullable String suggestedPrice) {
    this.suggestedPrice = suggestedPrice;
  }

  @DynamoDbAttribute(FETCHTCG_CARD_ID)
  public @Nullable String getFetchtcgCardId() {
    return fetchtcgCardId;
  }

  public void setFetchtcgCardId(@Nullable String fetchtcgCardId) {
    this.fetchtcgCardId = fetchtcgCardId;
  }

  @DynamoDbAttribute(FETCHTCG_SET_ID)
  public Integer getFetchtcgSetId() {
    return Objects.requireNonNull(fetchtcgSetId);
  }

  public void setFetchtcgSetId(Integer fetchtcgSetId) {
    this.fetchtcgSetId = fetchtcgSetId;
  }

  @DynamoDbAttribute(VERSION)
  public Integer getVersion() {
    return Objects.requireNonNull(version);
  }

  public void setVersion(Integer version) {
    this.version = version;
  }

  @DynamoDbAttribute(DIRTY)
  public Boolean getDirty() {
    return Objects.requireNonNull(dirty);
  }

  public void setDirty(Boolean dirty) {
    this.dirty = dirty;
  }

  @DynamoDbSecondaryPartitionKey(indexNames = GSI1_NAME)
  @DynamoDbAttribute(GSI1PK)
  public String getGsi1pk() {
    return Objects.requireNonNull(gsi1pk);
  }

  public void setGsi1pk(String gsi1pk) {
    this.gsi1pk = gsi1pk;
  }

  @DynamoDbSecondarySortKey(indexNames = GSI1_NAME)
  @DynamoDbAttribute(GSI1SK)
  public String getGsi1sk() {
    return Objects.requireNonNull(gsi1sk);
  }

  public void setGsi1sk(String gsi1sk) {
    this.gsi1sk = gsi1sk;
  }

  @DynamoDbSecondaryPartitionKey(indexNames = GSI2_NAME)
  @DynamoDbAttribute(GSI2PK)
  public String getGsi2pk() {
    return Objects.requireNonNull(gsi2pk);
  }

  public void setGsi2pk(String gsi2pk) {
    this.gsi2pk = gsi2pk;
  }

  @DynamoDbSecondarySortKey(indexNames = GSI2_NAME)
  @DynamoDbAttribute(GSI2SK)
  public String getGsi2sk() {
    return Objects.requireNonNull(gsi2sk);
  }

  public void setGsi2sk(String gsi2sk) {
    this.gsi2sk = gsi2sk;
  }

  public static InventorySkuItem create(
      String user,
      String skuId,
      String game,
      String externalId,
      String finish,
      String condition,
      String name,
      @Nullable String setCode,
      String setName,
      String collectorNumber,
      @Nullable String price,
      @Nullable String fetchtcgCardId,
      int fetchtcgSetId) {
    var sku = new InventorySkuItem();
    sku.setPk(InventorySkuItem.formatPk(user, skuId));
    sku.setSk(SORT_KEY);
    sku.setSkuId(skuId);
    sku.setGame(game);
    sku.setExternalId(externalId);
    sku.setFinish(finish);
    sku.setCondition(condition);
    sku.setName(name);
    sku.setSetCode(setCode);
    sku.setSetName(setName);
    sku.setCollectorNumber(collectorNumber);
    sku.setSuggestedPrice(price);
    sku.setFetchtcgCardId(fetchtcgCardId);
    sku.setFetchtcgSetId(fetchtcgSetId);
    sku.setVersion(1);
    sku.setDirty(true);
    sku.setGsi1pk(InventorySkuItem.formatGsi1pk(user, true));
    sku.setGsi1sk(formatGsi1sk(skuId));
    sku.setGsi2pk(InventorySkuItem.formatGsi2pk(user));
    sku.setGsi2sk(formatGsi2sk(game, name.toLowerCase(Locale.ROOT), skuId));

    return sku;
  }

  public static String formatPk(String user, String skuId) {
    return USER_PREFIX + user + "#SKU#" + skuId;
  }

  public static String formatUserPk(String user) {
    return USER_PREFIX + user;
  }

  public static String formatSk() {
    return SORT_KEY;
  }

  public static String formatGsi1pk(String user) {
    return formatGsi1pk(user, true);
  }

  public static String formatGsi1sk(String skuId) {
    return formatGsi1skPrefix() + skuId;
  }

  public static String formatGsi2sk(String game, String normalizedName, String skuId) {
    return "GAME#" + game + "#NAME#" + normalizedName + "#" + skuId;
  }

  public static String formatGsi2pk(String user) {
    return "USER#" + user + "#SKUS";
  }

  public static String formatGsi1pk(String user, boolean dirty) {
    return "USER#" + user + (dirty ? "#DIRTY" : "#CLEAN");
  }

  public static String formatGsi1skPrefix() {
    return "SKU#";
  }

  public static String formatGsi2skPrefix(@Nullable String game, String search) {
    if (game == null) {
      return "GAME#";
    }
    return "GAME#" + game + "#NAME#" + search;
  }
}
