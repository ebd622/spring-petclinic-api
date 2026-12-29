package org.springframework.samples.petclinic.owner;

import java.time.LocalDate;

import tools.jackson.databind.JsonNode;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.system.ApiConfiguration;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ApiConfiguration.Enabled
class VisitApiController {

	private final VisitService visits;

	VisitApiController(VisitService visits) {
		this.visits = visits;
	}

	@PostMapping(path = PetApiController.PETS + "/{petId}/visits", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	VisitView create(@PathVariable int ownerId, @PathVariable int petId, @RequestBody JsonNode body) {
		ApiInput input = new ApiInput(body);
		Visit visit = new Visit();
		visit.setDescription(input.text("description"));
		if (input.contains("date")) {
			visit.setDate(input.date("date"));
		}
		return VisitView.from(
				this.visits.book(ApiInput.positiveId(ownerId, "ownerId"), ApiInput.positiveId(petId, "petId"), visit));
	}

	record VisitView(int id, LocalDate date, String description) {

		static VisitView from(Visit visit) {
			return new VisitView(visit.getId(), visit.getDate(), visit.getDescription());
		}

	}

}
