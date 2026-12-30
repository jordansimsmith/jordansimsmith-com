package com.jordansimsmith.booktracker;

import com.jordansimsmith.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@Singleton
@NullMarked
public class BookValidator {

  static final Pattern OPEN_LIBRARY_WORK_ID_PATTERN = Pattern.compile("^OL[0-9]+W$");

  public static class ValidationException extends RuntimeException {
    public ValidationException(String message) {
      super(message);
    }
  }

  private final Clock clock;

  @Inject
  BookValidator(Clock clock) {
    this.clock = clock;
  }

  public Book validate(CreateBookRequest book, long epochSeconds) {
    var openLibraryWorkId = book.openLibraryWorkId();
    if (openLibraryWorkId == null || openLibraryWorkId.isBlank()) {
      throw new ValidationException("open_library_work_id is required");
    }
    if (!OPEN_LIBRARY_WORK_ID_PATTERN.matcher(openLibraryWorkId).matches()) {
      throw new ValidationException("open_library_work_id must match ^OL[0-9]+W$");
    }
    var title = book.title();
    if (title == null || title.isBlank()) {
      throw new ValidationException("title is required");
    }
    if (book.coverUrl() != null && book.coverUrl().isBlank()) {
      throw new ValidationException("cover_url must not be blank");
    }
    if (book.pageCount() != null && book.pageCount() <= 0) {
      throw new ValidationException("page_count must be a positive integer");
    }
    if (book.publicationYear() != null) {
      var maxYear = LocalDate.ofInstant(clock.now(), ZoneOffset.UTC).getYear() + 5;
      if (book.publicationYear() < 0 || book.publicationYear() > maxYear) {
        throw new ValidationException("publication_year must be between 0 and " + maxYear);
      }
    }
    var finishedDate = validateFinishedDate(book.finishedDate());
    var authors = book.authors();
    return new Book(
        openLibraryWorkId,
        title,
        authors != null ? authors : List.of(),
        book.coverUrl(),
        book.pageCount(),
        book.publicationYear(),
        finishedDate,
        epochSeconds,
        epochSeconds);
  }

  public String validateFinishedDate(@Nullable String finishedDate) {
    if (finishedDate == null || finishedDate.isBlank()) {
      throw new ValidationException("finished_date is required");
    }
    try {
      LocalDate.parse(finishedDate);
    } catch (DateTimeParseException e) {
      throw new ValidationException("finished_date must be in YYYY-MM-DD format");
    }
    return finishedDate;
  }
}
