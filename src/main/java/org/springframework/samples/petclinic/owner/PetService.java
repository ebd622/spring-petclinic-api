package org.springframework.samples.petclinic.owner;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;

@Service
class PetService {

	private final OwnerRepository owners;

	private final PetTypeRepository types;

	private final PetValidator validator = new PetValidator();

	PetService(OwnerRepository owners, PetTypeRepository types) {
		this.owners = owners;
		this.types = types;
	}

	List<PetType> types() {
		return this.types.findPetTypes();
	}

	PetType requireType(Integer id) {
		if (id == null) {
			throw ClinicOperationException.invalid("typeId", "required");
		}
		return this.types.findById(id).orElseThrow(() -> ClinicOperationException.invalid("typeId", "unknown"));
	}

	Pet requirePet(Owner owner, int petId) {
		Pet pet = owner.getPet(petId);
		if (pet == null) {
			throw ClinicOperationException.notFound();
		}
		return pet;
	}

	void validateDuplicate(Owner owner, Pet fields, Integer petId, Errors errors) {
		if (hasDuplicate(owner, fields, petId)) {
			errors.rejectValue("name", "duplicate", "already exists");
		}
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	Pet write(int ownerId, Integer petId, Pet fields) {
		this.owners.lockOwner(ownerId).orElseThrow(ClinicOperationException::notFound);
		Owner owner = this.owners.findById(ownerId).orElseThrow(ClinicOperationException::notFound);
		Pet pet = petId == null ? new Pet() : requirePet(owner, petId);
		var errors = new BeanPropertyBindingResult(fields, "pet");
		this.validator.validate(fields, errors);
		ClinicOperationException.rejectInvalid(errors);
		if (hasDuplicate(owner, fields, petId)) {
			throw ClinicOperationException.duplicatePet();
		}
		pet.setName(fields.getName());
		pet.setBirthDate(fields.getBirthDate());
		pet.setType(fields.getType());
		if (petId == null) {
			owner.addPet(pet);
		}
		try {
			this.owners.flush();
		}
		catch (DataIntegrityViolationException ex) {
			String message = ex.getMessage();
			if (message != null && message.toLowerCase(Locale.ROOT).contains("unique_owner_pet_name")) {
				throw ClinicOperationException.duplicatePet();
			}
			throw ex;
		}
		return pet;
	}

	private boolean hasDuplicate(Owner owner, Pet fields, Integer petId) {
		String name = fields.getName();
		return StringUtils.hasText(name) && owner.getPets()
			.stream()
			.anyMatch(
					existing -> !Objects.equals(existing.getId(), petId) && name.equalsIgnoreCase(existing.getName()));
	}

}
