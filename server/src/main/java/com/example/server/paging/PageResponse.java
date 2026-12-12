package com.example.server.paging;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * One page of a list that can grow without limit.
 *
 * @param page counted from 0
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

	public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> toItem) {
		return new PageResponse<>(
				page.getContent().stream().map(toItem).toList(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages());
	}
}
