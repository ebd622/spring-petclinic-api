package org.springframework.samples.petclinic.owner;

import java.time.LocalDate;

import jakarta.validation.Validator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.Errors;

@Service
class VisitService {

	private final OwnerService owners;

	private final PetService pets;

	private final OwnerRepository repository;

	private final Validator validator;

	VisitService(OwnerService owners, PetService pets, OwnerRepository repository, Validator validator) {
		this.owners = owners;
		this.pets = pets;
		this.repository = repository;
		this.validator = validator;
	}

	static void validateDate(Visit visit, Errors errors) {
		if (!errors.hasFieldErrors("date") && !isValidDate(visit.getDate())) {
			errors.rejectValue("date", "typeMismatch.visitDate");
		}
	}

	private static boolean isValidDate(LocalDate date) {
		return date != null && !date.isBefore(Visit.earliestDate());
	}

	Pet petWithHistory(int ownerId, int petId) {
		return this.pets.requirePet(this.owners.require(ownerId), petId);
	}

	@Transactional
	Visit book(int ownerId, int petId, Visit visit) {
		Pet pet = petWithHistory(ownerId, petId);
		ClinicOperationException.rejectInvalid(this.validator.validate(visit));
		if (!isValidDate(visit.getDate())) {
			throw ClinicOperationException.invalid("date", "typeMismatch.visitDate");
		}
		pet.addVisit(visit);
		this.repository.flush();
		return visit;
	}

}
