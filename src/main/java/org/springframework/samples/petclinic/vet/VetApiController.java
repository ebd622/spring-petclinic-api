package org.springframework.samples.petclinic.vet;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.system.ApiConfiguration;
import org.springframework.samples.petclinic.system.ApiPage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ApiConfiguration.Enabled
class VetApiController {

	private final VetService vets;

	VetApiController(VetService vets) {
		this.vets = vets;
	}

	@GetMapping(path = ApiConfiguration.PATH + "/vets", produces = MediaType.APPLICATION_JSON_VALUE)
	ApiPage<VetView> list(@RequestParam(required = false) String page) {
		return ApiPage.from(this.vets.list(ApiPage.byId(page)).map(VetView::from));
	}

	record VetView(int id, String firstName, String lastName, List<String> specialties) {

		static VetView from(Vet vet) {
			return new VetView(vet.getId(), vet.getFirstName(), vet.getLastName(),
					vet.getSpecialties().stream().map(Specialty::getName).toList());
		}

	}

}
