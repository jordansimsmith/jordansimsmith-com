package com.jordansimsmith.packinglist;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@Singleton
@NullMarked
public class TripValidator {

  public static class ValidationException extends RuntimeException {
    public ValidationException(String message) {
      super(message);
    }
  }

  public record ValidatedTrip(
      String name,
      String destination,
      String departureDate,
      String returnDate,
      List<Trip.Item> items) {}

  @Inject
  TripValidator() {}

  public ValidatedTrip validate(CreateTripRequest request) {
    return validate(
        request.name(),
        request.destination(),
        request.departureDate(),
        request.returnDate(),
        request.items());
  }

  public ValidatedTrip validate(UpdateTripRequest request) {
    return validate(
        request.name(),
        request.destination(),
        request.departureDate(),
        request.returnDate(),
        request.items());
  }

  private ValidatedTrip validate(
      @Nullable String name,
      @Nullable String destination,
      @Nullable String departureDate,
      @Nullable String returnDate,
      @Nullable List<TripRequestItem> items) {
    if (name == null || name.isBlank()) {
      throw new ValidationException("name is required");
    }
    if (destination == null || destination.isBlank()) {
      throw new ValidationException("destination is required");
    }
    if (departureDate == null || departureDate.isBlank()) {
      throw new ValidationException("departure_date is required");
    }
    if (returnDate == null || returnDate.isBlank()) {
      throw new ValidationException("return_date is required");
    }
    if (!isValidLocalDate(departureDate)) {
      throw new ValidationException("departure_date must be in YYYY-MM-DD format");
    }
    if (!isValidLocalDate(returnDate)) {
      throw new ValidationException("return_date must be in YYYY-MM-DD format");
    }
    if (items == null || items.isEmpty()) {
      throw new ValidationException("items is required");
    }

    var normalizedNames = new HashSet<String>();
    var validatedItems = new ArrayList<Trip.Item>();
    for (var item : items) {
      if (item.name() == null || item.name().isBlank()) {
        throw new ValidationException("item name is required");
      }
      if (item.category() == null || item.category().isBlank()) {
        throw new ValidationException("item category is required");
      }
      if (item.quantity() < 1) {
        throw new ValidationException("quantity must be >= 1");
      }
      if (item.status() == null || item.status().isBlank()) {
        throw new ValidationException("item status is required");
      }
      try {
        TripItemStatus.fromValue(item.status());
      } catch (IllegalArgumentException e) {
        throw new ValidationException("invalid item status: " + item.status());
      }

      var normalizedName = normalizeName(item.name());
      if (normalizedNames.contains(normalizedName)) {
        throw new ValidationException("duplicate item name: " + item.name());
      }
      normalizedNames.add(normalizedName);
      validatedItems.add(
          new Trip.Item(item.name(), item.category(), item.quantity(), item.tags(), item.status()));
    }
    return new ValidatedTrip(
        name, destination, departureDate, returnDate, List.copyOf(validatedItems));
  }

  private boolean isValidLocalDate(String date) {
    try {
      LocalDate.parse(date);
      return true;
    } catch (DateTimeParseException e) {
      return false;
    }
  }

  private String normalizeName(String name) {
    return name.toLowerCase().trim().replaceAll("\\s+", " ");
  }
}
