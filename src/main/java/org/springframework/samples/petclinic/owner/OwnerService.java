package org.springframework.samples.petclinic.owner;

import java.util.List;
import java.util.Optional;

import jakarta.validation.Validator;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OwnerService {

	private final OwnerRepository owners;

	private final Validator validator;

	OwnerService(OwnerRepository owners, Validator validator) {
		this.owners = owners;
		this.validator = validator;
	}

	String searchPrefix(String lastName) {
		return lastName == null ? "" : lastName.strip();
	}

	Page<Owner> search(String prefix, int page) {
		return this.owners.findByLastNameStartingWith(prefix, PageRequest.of(Math.max(page, 1) - 1, 5));
	}

	Page<OwnerRepository.OwnerSummary> searchSummaries(String lastName, Pageable page) {
		String prefix = searchPrefix(lastName);
		if (page.getOffset() > Integer.MAX_VALUE) {
			return new PageImpl<>(List.of(), page, this.owners.countByLastNameStartingWith(prefix));
		}
		return this.owners.findProjectedByLastNameStartingWith(prefix, page);
	}

	Optional<Owner> find(int id) {
		return this.owners.findById(id);
	}

	Owner require(int id) {
		return find(id).orElseThrow(ClinicOperationException::notFound);
	}

	@Transactional
	Owner create(Owner fields) {
		ClinicOperationException.rejectInvalid(this.validator.validate(fields));
		this.owners.save(fields);
		return fields;
	}

	@Transactional
	Owner update(int id, Owner fields) {
		Owner owner = require(id);
		ClinicOperationException.rejectInvalid(this.validator.validate(fields));
		owner.setFirstName(fields.getFirstName());
		owner.setLastName(fields.getLastName());
		owner.setAddress(fields.getAddress());
		owner.setCity(fields.getCity());
		owner.setTelephone(fields.getTelephone());
		this.owners.save(owner);
		return owner;
	}

}
