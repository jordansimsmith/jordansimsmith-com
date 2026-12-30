package com.jordansimsmith.booktracker;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record CreateBookRequest(
    @JsonProperty("open_library_work_id") @Nullable String openLibraryWorkId,
    @JsonProperty("title") @Nullable String title,
    @JsonProperty("authors") @Nullable List<String> authors,
    @JsonProperty("cover_url") @Nullable String coverUrl,
    @JsonProperty("page_count") @Nullable Integer pageCount,
    @JsonProperty("publication_year") @Nullable Integer publicationYear,
    @JsonProperty("finished_date") @Nullable String finishedDate) {}
