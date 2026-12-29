package org.springframework.samples.petclinic.system;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.samples.petclinic.owner.ClinicOperationException;

public record ApiPage<T>(int page, int pageSize, long totalItems, int totalPages, List<T> items) {

	public static PageRequest byId(String page) {
		int number = 1;
		if (page != null) {
			try {
				number = Integer.parseInt(page);
			}
			catch (NumberFormatException ex) {
				throw ClinicOperationException.invalid("page", "invalid");
			}
			if (number < 1) {
				throw ClinicOperationException.invalid("page", "invalid");
			}
		}
		return PageRequest.of(number - 1, 5, Sort.by("id"));
	}

	public static <T> ApiPage<T> from(Page<T> page) {
		return new ApiPage<>(page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages(),
				page.getContent());
	}

}
