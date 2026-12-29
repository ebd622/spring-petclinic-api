package org.springframework.samples.petclinic.owner;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import tools.jackson.databind.JsonNode;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.system.ApiConfiguration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ApiConfiguration.Enabled
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
class PetApiController {

	static final String PETS = OwnerApiController.PATH + "/{ownerId}/pets";

	private final PetService pets;

	private final VisitService visits;

	PetApiController(PetService pets, VisitService visits) {
		this.pets = pets;
		this.visits = visits;
	}

	@GetMapping(ApiConfiguration.PATH + "/pet-types")
	List<PetTypeView> types() {
		return this.pets.types().stream().map(PetTypeView::from).toList();
	}

	@GetMapping(PETS + "/{petId}")
	PetDetail get(@PathVariable int ownerId, @PathVariable int petId) {
		return PetDetail.from(this.visits.petWithHistory(ApiInput.positiveId(ownerId, "ownerId"),
				ApiInput.positiveId(petId, "petId")));
	}

	@PostMapping(path = PETS, consumes = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<PetDetail> create(@PathVariable int ownerId, @RequestBody JsonNode body) {
		Pet pet = this.pets.write(ApiInput.positiveId(ownerId, "ownerId"), null, fields(body));
		URI location = URI.create(OwnerApiController.PATH + "/" + ownerId + "/pets/" + pet.getId());
		return ResponseEntity.created(location).body(PetDetail.from(pet));
	}

	@PutMapping(path = PETS + "/{petId}", consumes = MediaType.APPLICATION_JSON_VALUE)
	PetDetail update(@PathVariable int ownerId, @PathVariable int petId, @RequestBody JsonNode body) {
		return PetDetail.from(this.pets.write(ApiInput.positiveId(ownerId, "ownerId"),
				ApiInput.positiveId(petId, "petId"), fields(body)));
	}

	private Pet fields(JsonNode body) {
		ApiInput input = new ApiInput(body);
		Pet pet = new Pet();
		pet.setName(input.text("name"));
		pet.setBirthDate(input.date("birthDate"));
		pet.setType(this.pets.requireType(input.id("typeId")));
		return pet;
	}

	record PetDetail(int id, String name, LocalDate birthDate, PetTypeView type,
			List<VisitApiController.VisitView> visits) {

		static PetDetail from(Pet pet) {
			return new PetDetail(pet.getId(), pet.getName(), pet.getBirthDate(), PetTypeView.from(pet.getType()),
					pet.getVisits().stream().map(VisitApiController.VisitView::from).toList());
		}

	}

	record PetTypeView(int id, String name) {

		static PetTypeView from(PetType type) {
			return new PetTypeView(type.getId(), type.getName());
		}

	}

}
