package com.jordansimsmith.pricetracker;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ProductsFactoryImpl implements ProductsFactory {
  private record CatalogProduct(String id, String pathAndQuery, String name) {}

  private final URI chemistWarehouseBaseUri;
  private final URI nzProteinBaseUri;
  private final URI sportsfuelBaseUri;
  private final URI vivobarefootBaseUri;

  private static final List<CatalogProduct> CHEMIST_WAREHOUSE_PRODUCTS =
      List.of(
          new CatalogProduct(
              "chemist-warehouse-98676",
              "/buy/98676/inc-100-dynamic-whey-cookies-and-cream-flavour-2kg",
              "Chemist Warehouse - Dynamic Whey 2kg - Cookies and Cream"),
          new CatalogProduct(
              "chemist-warehouse-74330",
              "/buy/74330/inc-100-dynamic-whey-vanilla-flavour-2kg",
              "Chemist Warehouse - Dynamic Whey 2kg - Vanilla"),
          new CatalogProduct(
              "chemist-warehouse-74329",
              "/buy/74329/inc-100-dynamic-whey-chocolate-flavour-2kg",
              "Chemist Warehouse - Dynamic Whey 2kg - Chocolate"),
          new CatalogProduct(
              "chemist-warehouse-98677",
              "/buy/98677/inc-100-dynamic-whey-choc-mint-flavour-2kg",
              "Chemist Warehouse - Dynamic Whey 2kg - Choc mint"),
          new CatalogProduct(
              "chemist-warehouse-79763",
              "/buy/79763/inc-micellar-casein-vanilla-2kg",
              "INC Micellar Casein Vanilla 2kg"),
          new CatalogProduct(
              "chemist-warehouse-79762",
              "/buy/79762/inc-micellar-casein-chocolate-2kg",
              "INC Micellar Casein Chocolate 2kg"),
          new CatalogProduct(
              "chemist-warehouse-74332",
              "/buy/74332/inc-100-wpi-vanilla-flavour-2kg",
              "INC 100% WPI Vanilla Flavour 2kg"),
          new CatalogProduct(
              "chemist-warehouse-74331",
              "/buy/74331/inc-100-wpi-chocolate-flavour-2kg",
              "INC 100% WPI Chocolate Flavour 2kg"),
          new CatalogProduct(
              "chemist-warehouse-74350",
              "/buy/74350/inc-shred-max-pro-vanilla-flavour-2kg",
              "INC Shred Max Pro Vanilla Flavour 2kg"),
          new CatalogProduct(
              "chemist-warehouse-74347",
              "/buy/74347/inc-shred-max-pro-chocolate-flavour-2kg",
              "INC Shred Max Pro Chocolate Flavour 2kg"),
          new CatalogProduct(
              "chemist-warehouse-74336",
              "/buy/74336/inc-creatine-500g",
              "Chemist Warehouse - INC Creatine 500g"),
          new CatalogProduct(
              "chemist-warehouse-91351",
              "/buy/91351/musashi-creatine-unflavoured-350g",
              "Chemist Warehouse - Musashi Creatine Unflavoured 350g"),
          new CatalogProduct(
              "chemist-warehouse-111308",
              "/buy/111308/inc-high-protein-bar-choc-chip-cookie-dough-100g",
              "Chemist Warehouse - INC High Protein Bar Choc Chip Cookie Dough 100g"),
          new CatalogProduct(
              "chemist-warehouse-111307",
              "/buy/111307/inc-high-protein-bar-choc-brownie-100g",
              "Chemist Warehouse - INC High Protein Bar Choc Brownie 100g"),
          new CatalogProduct(
              "chemist-warehouse-111309",
              "/buy/111309/inc-high-protein-bar-peanut-butter-fudge-100g",
              "Chemist Warehouse - INC High Protein Bar Peanut Butter Fudge 100g"),
          new CatalogProduct(
              "chemist-warehouse-111303",
              "/buy/111303/inc-shred-max-protein-bar-raspberry-coconut-60g",
              "INC Shred Max Protein Bar Raspberry Coconut 60g"),
          new CatalogProduct(
              "chemist-warehouse-111301",
              "/buy/111301/inc-shred-max-protein-bar-choc-crunch-60g",
              "INC Shred Max Protein Bar Choc Crunch 60g"),
          new CatalogProduct(
              "chemist-warehouse-111305",
              "/buy/111305/inc-low-carb-protein-bar-choc-chip-mint-60g",
              "INC Low Carb Protein Bar Choc Chip Mint 60g"),
          new CatalogProduct(
              "chemist-warehouse-111302",
              "/buy/111302/inc-shred-max-protein-bar-peanut-caramel-60g",
              "INC Shred Max Protein Bar Peanut Caramel 60g"),
          new CatalogProduct(
              "chemist-warehouse-111304",
              "/buy/111304/inc-low-carb-protein-bar-choc-caramel-60g",
              "INC Low Carb Protein Bar Choc Caramel 60g"),
          new CatalogProduct(
              "chemist-warehouse-111306",
              "/buy/111306/inc-low-carb-protein-bar-cookies-cream-60g",
              "INC Low Carb Protein Bar Cookies & Cream 60g"),
          new CatalogProduct(
              "chemist-warehouse-120088",
              "/buy/120088/musashi-electrolytes-blue-raspberry-300g",
              "Musashi Electrolytes Blue Raspberry 300g"),
          new CatalogProduct(
              "chemist-warehouse-101969",
              "/buy/101969/musashi-electrolytes-watermelon-300g",
              "Musashi Electrolytes Watermelon 300g"),
          new CatalogProduct(
              "chemist-warehouse-80063",
              "/buy/80063/quest-protein-bar-white-chocolate-raspberry-60g",
              "Quest Protein Bar White Chocolate Raspberry 60g"),
          new CatalogProduct(
              "chemist-warehouse-82946",
              "/buy/82946/quest-protein-bar-smores-60g",
              "Quest Protein Bar Smores 60g"),
          new CatalogProduct(
              "chemist-warehouse-136022",
              "/buy/136022/quest-protein-bar-dipped-cookies-cream-50g",
              "Quest Protein Bar Dipped Cookies & Cream 50g"),
          new CatalogProduct(
              "chemist-warehouse-88817",
              "/buy/88817/quest-protein-bar-birthday-cake-60g",
              "Quest Protein Bar Birthday Cake 60g"),
          new CatalogProduct(
              "chemist-warehouse-80060",
              "/buy/80060/quest-protein-bar-chocolate-chip-cookie-dough-60g",
              "Quest Protein Bar Chocolate Chip Cookie Dough 60g"),
          new CatalogProduct(
              "chemist-warehouse-82940",
              "/buy/82940/quest-protein-bar-chocolate-brownie-60g",
              "Quest Protein Bar Chocolate Brownie 60g"),
          new CatalogProduct(
              "chemist-warehouse-80061",
              "/buy/80061/quest-protein-bar-cookies-cream-60g",
              "Quest Protein Bar Cookies & Cream 60g"),
          new CatalogProduct(
              "chemist-warehouse-136023",
              "/buy/136023/quest-protein-bar-dipped-choc-chip-cookie-dough-50g",
              "Quest Protein Bar Dipped Choc Chip Cookie Dough 50g"),
          new CatalogProduct(
              "chemist-warehouse-63104",
              "/buy/63104/ego-qv-flare-up-cream-100g",
              "Ego QV Flare Up Cream 100g"));

  private static final List<CatalogProduct> NZ_PROTEIN_PRODUCTS =
      List.of(
          new CatalogProduct(
              "nz-protein-nz-whey",
              "/product/nz-whey-1kg-2-2lbs",
              "NZ Protein - NZ Whey 1kg (2.2lbs)"));

  private static final List<CatalogProduct> SPORTSFUEL_PRODUCTS =
      List.of(
          new CatalogProduct(
              "sportsfuel-clean-nutrition",
              "/products/clean-nutrition-whey-protein-1kg?variant=14788899504195",
              "Sportsfuel - Clean Nutrition Whey Protein 1kg - Vanilla"));

  private static final List<CatalogProduct> VIVOBAREFOOT_PRODUCTS =
      List.of(
          new CatalogProduct(
              "vivo-tracker-forest",
              "/products/tracker-forest-esc-mens-bracken",
              "Vivobarefoot - Tracker Forest ESC Men's - Bracken"));

  public ProductsFactoryImpl(
      URI chemistWarehouseBaseUri,
      URI nzProteinBaseUri,
      URI sportsfuelBaseUri,
      URI vivobarefootBaseUri) {
    this.chemistWarehouseBaseUri = chemistWarehouseBaseUri;
    this.nzProteinBaseUri = nzProteinBaseUri;
    this.sportsfuelBaseUri = sportsfuelBaseUri;
    this.vivobarefootBaseUri = vivobarefootBaseUri;
  }

  @Override
  public List<Product> findProducts() {
    var allProducts = new ArrayList<Product>();
    allProducts.addAll(buildProducts(chemistWarehouseBaseUri, CHEMIST_WAREHOUSE_PRODUCTS));
    allProducts.addAll(buildProducts(nzProteinBaseUri, NZ_PROTEIN_PRODUCTS));
    allProducts.addAll(buildProducts(sportsfuelBaseUri, SPORTSFUEL_PRODUCTS));
    allProducts.addAll(buildProducts(vivobarefootBaseUri, VIVOBAREFOOT_PRODUCTS));
    return allProducts;
  }

  @Override
  public Product getProduct(String id) {
    return findProducts().stream()
        .filter(product -> product.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Unknown product ID: " + id));
  }

  private static List<Product> buildProducts(URI baseUri, List<CatalogProduct> catalogProducts) {
    return catalogProducts.stream()
        .map(
            product ->
                new Product(product.id(), baseUri.resolve(product.pathAndQuery()), product.name()))
        .toList();
  }
}
