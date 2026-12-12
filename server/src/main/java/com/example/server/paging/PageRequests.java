package com.example.server.paging;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PageRequests {
	public static final int MAX_SIZE = 100;

	private PageRequests() {
	}

	/** Newest first by {@code property}, and by id among equals so that no item is on two pages. */
	public static Pageable newestFirst(int page, int size, String property) {
		if (page < 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The page number cannot be negative");
		}
		if (size < 1 || size > MAX_SIZE) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The page size must be between 1 and " + MAX_SIZE);
		}
		return PageRequest.of(page, size, Sort.by(property).descending().and(Sort.by("id")));
	}
}
