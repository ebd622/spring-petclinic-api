package org.springframework.samples.petclinic.owner;

import java.net.URI;
import java.util.List;

import tools.jackson.databind.JsonNode;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.system.ApiConfiguration;
import org.springframework.samples.petclinic.system.ApiPage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ApiConfiguration.Enabled
@RequestMapping(path = OwnerApiController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
class OwnerApiController {

	static final String PATH = ApiConfiguration.PATH + "/owners";

	private final OwnerService owners;

	OwnerApiController(OwnerService owners) {
		this.owners = owners;
	}

	@GetMapping
	ApiPage<OwnerSummary> search(@RequestParam(required = false) String lastName,
			@RequestParam(required = false) String page) {
		return ApiPage.from(this.owners.searchSummaries(lastName, ApiPage.byId(page)).map(OwnerSummary::from));
	}

	@GetMapping("/{ownerId}")
	OwnerDetail get(@PathVariable int ownerId) {
		return OwnerDetail.from(this.owners.require(ApiInput.positiveId(ownerId, "ownerId")));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<OwnerDetail> create(@RequestBody JsonNode body) {
		Owner owner = this.owners.create(fields(body));
		return ResponseEntity.created(URI.create(PATH + "/" + owner.getId())).body(OwnerDetail.from(owner));
	}

	@PutMapping(path = "/{ownerId}", consumes = MediaType.APPLICATION_JSON_VALUE)
	OwnerDetail update(@PathVariable int ownerId, @RequestBody JsonNode body) {
		return OwnerDetail.from(this.owners.update(ApiInput.positiveId(ownerId, "ownerId"), fields(body)));
	}

	private static Owner fields(JsonNode body) {
		ApiInput input = new ApiInput(body);
		Owner owner = new Owner();
		owner.setFirstName(input.text("firstName"));
		owner.setLastName(input.text("lastName"));
		owner.setAddress(input.text("address"));
		owner.setCity(input.text("city"));
		owner.setTelephone(input.text("telephone"));
		return owner;
	}

	record OwnerSummary(int id, String firstName, String lastName, String address, String city, String telephone) {

		static OwnerSummary from(OwnerRepository.OwnerSummary owner) {
			return new OwnerSummary(owner.getId(), owner.getFirstName(), owner.getLastName(), owner.getAddress(),
					owner.getCity(), owner.getTelephone());
		}

	}

	record OwnerDetail(int id, String firstName, String lastName, String address, String city, String telephone,
			List<PetApiController.PetDetail> pets) {

		static OwnerDetail from(Owner owner) {
			return new OwnerDetail(owner.getId(), owner.getFirstName(), owner.getLastName(), owner.getAddress(),
					owner.getCity(), owner.getTelephone(),
					owner.getPets().stream().map(PetApiController.PetDetail::from).toList());
		}

	}

}
