package org.springframework.samples.petclinic.vet;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
class VetService {

	private final VetRepository vets;

	VetService(VetRepository vets) {
		this.vets = vets;
	}

	Page<Vet> legacyPage(int page) {
		return this.vets.findAll(PageRequest.of(Math.max(page, 1) - 1, 5));
	}

	Collection<Vet> legacyList() {
		return this.vets.findAll();
	}

	Page<Vet> list(Pageable page) {
		if (page.getOffset() > Integer.MAX_VALUE) {
			return new PageImpl<>(List.of(), page, this.vets.count());
		}
		return this.vets.findAll(page);
	}

}
